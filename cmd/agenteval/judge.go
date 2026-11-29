package main

import (
	"encoding/json"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strings"

	"go.yaml.in/yaml/v3"
)

// A verdict is a judge's answer for one checklist item.
type verdict struct {
	Met    bool   `json:"met"`
	Reason string `json:"reason"`
}

// maxChange caps the change a judge reads; a larger one is cut, and the judge is told so.
const maxChange = 200_000

const verdictSchema = `{"type":"object","additionalProperties":false,"properties":{"items":{"type":"array",` +
	`"items":{"type":"object","additionalProperties":false,` +
	`"properties":{"id":{"type":"string"},"met":{"type":"boolean"},"reason":{"type":"string"}},` +
	`"required":["id","met","reason"]}}},"required":["items"]}`

// docs are files a judge does not read: prose about the change, where an agent names the guides it followed.
var docs = []string{":!.agents", ":!*.md", ":!*.mdx", ":!*.adoc", ":!*.txt"}

// citation finds what would tell a judge the agent read the guides: "(caching guide, step 3)", "database guide,
// step 7", a checklist ID such as CACHE-05.
var citation = regexp.MustCompile(`(?i)\([^()\n]*\bguide\b[^()\n]*\)|\b[\w-]+ guide,? steps? \d+(?:(?:,| and) \d+)*|\b[A-Z]{2,6}-\d{2}\b`)

// checklist reads the text of every checklist item, by ID.
func checklist(path string) (map[string]string, error) {
	raw, err := os.ReadFile(path)
	if err != nil {
		return nil, err
	}
	var items []struct {
		ID   string `yaml:"id"`
		Text string `yaml:"text"`
	}
	if err := yaml.Unmarshal(raw, &items); err != nil {
		return nil, err
	}
	out := map[string]string{}
	for _, it := range items {
		out[it.ID] = it.Text
	}
	return out, nil
}

// change is what the agent wrote: the diff from base and every new file, without documentation files, comment
// lines and guide citations, so a judge rates what the code and the configuration do, not which guide the agent
// says it followed.
func change(dir, base string) (string, error) {
	git := func(args ...string) (string, error) {
		cmd := exec.Command("git", args...)
		cmd.Dir = dir
		out, err := cmd.Output()
		return string(out), err
	}
	diff, err := git(append([]string{"diff", base, "--", "."}, docs...)...)
	if err != nil {
		return "", err
	}
	var b strings.Builder
	b.WriteString(withoutComments(diff))
	untracked, err := git(append([]string{"ls-files", "--others", "--exclude-standard", "--", "."}, docs...)...)
	if err != nil {
		return "", err
	}
	for _, f := range strings.Fields(untracked) {
		data, err := os.ReadFile(filepath.Join(dir, f))
		if err != nil {
			continue
		}
		fmt.Fprintf(&b, "\n+++ new file %s\n", f)
		for _, line := range strings.Split(string(data), "\n") {
			b.WriteString(withoutComments("+" + line + "\n"))
		}
	}
	out := citation.ReplaceAllString(b.String(), "")
	if len(out) > maxChange {
		out = out[:maxChange] + "\n[the change is longer; the rest was cut]\n"
	}
	return out, nil
}

// withoutComments drops added or removed lines that hold only a comment (Java, Kotlin, YAML, SQL, shell, XML).
func withoutComments(diff string) string {
	var b strings.Builder
	for _, line := range strings.SplitAfter(diff, "\n") {
		if len(line) > 0 && (line[0] == '+' || line[0] == '-') && !strings.HasPrefix(line, "+++") && !strings.HasPrefix(line, "---") {
			body := strings.TrimSpace(line[1:])
			if strings.HasPrefix(body, "//") || strings.HasPrefix(body, "/*") || strings.HasPrefix(body, "*") ||
				strings.HasPrefix(body, "#") || strings.HasPrefix(body, "--") || strings.HasPrefix(body, "<!--") {
				continue
			}
		}
		b.WriteString(line)
	}
	return b.String()
}

// judge asks one judge ("claude:opus" or "codex:<model>"), with no project instructions and the change inline,
// whether the change meets each of the scenario's items.
func judge(sc scenario, dir, base string, items map[string]string, who string) (map[string]verdict, error) {
	if len(sc.Judge) == 0 {
		return nil, nil
	}
	text, err := change(dir, base)
	if err != nil {
		return nil, fmt.Errorf("read the change: %v", err)
	}
	var list strings.Builder
	for _, id := range sc.Judge {
		t, ok := items[id]
		if !ok {
			return nil, fmt.Errorf("no checklist item %s", id)
		}
		fmt.Fprintf(&list, "- %s: %s\n", id, t)
		if r := sc.Rubric[id]; r != "" {
			fmt.Fprintf(&list, "  In this task, it is met when: %s\n", r)
		}
	}
	prompt := "You review a code change in a Spring Boot service against items of a production checklist.\n\n" +
		"The task the developer was given:\n" + sc.Task + "\n\n" +
		"For each item below, decide whether the change meets it, as the item's rule for this task says. " +
		"Any implementation that does what the rule asks counts. " +
		"Comments and documentation were removed: judge only what the code and the configuration do. " +
		"Give a one-sentence reason that names the file or setting.\n\n" +
		"Items:\n" + list.String() + "\nThe change (a git diff, then new files):\n\n" + text
	tmp, err := os.MkdirTemp("", "agenteval-judge-")
	if err != nil {
		return nil, err
	}
	defer os.RemoveAll(tmp)
	agent, model, _ := strings.Cut(who, ":")
	var payload []byte
	switch agent {
	case "claude":
		cmd := exec.Command("claude", "-p", "--tools", "", "--setting-sources", "project,local",
			"--no-session-persistence", "--output-format", "json", "--json-schema", verdictSchema, "--model", model)
		cmd.Dir = tmp
		cmd.Stdin = strings.NewReader(prompt)
		out, err := cmd.Output()
		if err != nil {
			return nil, fmt.Errorf("claude: %v", err)
		}
		var reply struct {
			Result           string          `json:"result"`
			StructuredOutput json.RawMessage `json:"structured_output"`
		}
		if err := json.Unmarshal(out, &reply); err != nil {
			return nil, fmt.Errorf("claude reply: %v", err)
		}
		payload = reply.StructuredOutput
		if len(payload) == 0 || string(payload) == "null" {
			payload = []byte(reply.Result)
		}
	case "codex":
		schema := filepath.Join(tmp, "schema.json")
		last := filepath.Join(tmp, "verdicts.json")
		if err := os.WriteFile(schema, []byte(verdictSchema), 0o644); err != nil {
			return nil, err
		}
		cmd := exec.Command("codex", "exec", "-s", "read-only", "--skip-git-repo-check", "-C", tmp, "-m", model,
			"--output-schema", schema, "-o", last, "-")
		cmd.Dir = tmp
		cmd.Stdin = strings.NewReader(prompt)
		if out, err := cmd.CombinedOutput(); err != nil {
			return nil, fmt.Errorf("codex: %v: %s", err, tail(out))
		}
		if payload, err = os.ReadFile(last); err != nil {
			return nil, err
		}
	default:
		return nil, fmt.Errorf("unknown judge %q", who)
	}
	var verdicts struct {
		Items []struct {
			ID     string `json:"id"`
			Met    bool   `json:"met"`
			Reason string `json:"reason"`
		} `json:"items"`
	}
	if err := json.Unmarshal(payload, &verdicts); err != nil {
		return nil, fmt.Errorf("verdicts: %v: %s", err, payload)
	}
	got := map[string]verdict{}
	for _, v := range verdicts.Items {
		if contains(sc.Judge, v.ID) {
			got[v.ID] = verdict{Met: v.Met, Reason: v.Reason}
		}
	}
	if len(got) != len(sc.Judge) {
		return nil, fmt.Errorf("answered %d of %d items", len(got), len(sc.Judge))
	}
	return got, nil
}

func tail(b []byte) string {
	if len(b) > 400 {
		b = b[len(b)-400:]
	}
	return string(b)
}

func contains(list []string, s string) bool {
	for _, x := range list {
		if x == s {
			return true
		}
	}
	return false
}
