// Command agenteval gives coding agents tasks on freshly generated projects and checks what they changed, with and
// without the "Pyahu in this project" section of AGENTS.md and the skill folder (ADR 0009).
//
//	go run ./cmd/agenteval [-generator https://start.pyahu.io] [-agent claude,codex] [-condition with,without]
//	                       [-only valkey-local] [-out $TMPDIR/pyahu-agenteval]
//
// Each run generates a project, commits it, removes the section and the skill for "without", runs the agent headless
// in the project with the scenario's task, then runs every check in evals/agents/scenarios.yaml. The agents edit
// files only: Claude Code may read, write and run read-only git and file commands; Codex runs in its workspace-write
// sandbox. Neither builds the project. User-level instructions are left out where the tool allows it (Claude Code's
// --setting-sources), so a run sees what any team member's tool sees. Runs cost model time: run them on purpose.
package main

import (
	"archive/zip"
	"bytes"
	"context"
	"encoding/json"
	"flag"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strings"
	"time"

	"go.yaml.in/yaml/v3"
)

type suite struct {
	Preamble  string     `yaml:"preamble"`
	Scenarios []scenario `yaml:"scenarios"`
}

type scenario struct {
	ID      string            `yaml:"id"`
	Title   string            `yaml:"title"`
	Options map[string]string `yaml:"options"`
	Task    string            `yaml:"task"`
	Checks  []check           `yaml:"checks"`
	// Judge lists checklist items (data/checklist.yaml) a model rates the change against: the advice of the guides
	// that the project's files do not show. They score how well the change is done; they never fail a run.
	Judge []string `yaml:"judge"`
	// Rubric says what meets an item in this task, so every run is rated by the same reading of it.
	Rubric map[string]string `yaml:"rubric"`
}

type check struct {
	Name string `yaml:"name"`
	Run  string `yaml:"run"`
}

type result struct {
	Scenario  string          `json:"scenario"`
	Agent     string          `json:"agent"`
	Condition string          `json:"condition"`
	Dir       string          `json:"dir"`
	Passed    bool            `json:"passed"`
	Checks    map[string]bool `json:"checks"`
	// Judged holds each judge's verdicts, by judge ("claude:opus") and then by checklist item.
	Judged map[string]map[string]verdict `json:"judged,omitempty"`
	// JudgedV1 keeps the first verdicts, one judge without a rubric (2026-11-29), for the record.
	JudgedV1   json.RawMessage `json:"judgedV1,omitempty"`
	ReadGuides bool            `json:"readGuides"`
	Seconds    int             `json:"seconds"`
	Error      string          `json:"error,omitempty"`
}

// skillPath is where a generated project carries the guides; a transcript that names it shows the agent read them.
const skillPath = ".agents/skills/pyahu-production-guides"

// Judging: off unless -judge is given, since each verdict costs a model call.
var (
	judges     []string
	judgeItems map[string]string
)

var section = regexp.MustCompile(`(?s)## Pyahu in this project\n.*?\n(## )`)

func main() {
	file := flag.String("scenarios", "evals/agents/scenarios.yaml", "the scenarios")
	generator := flag.String("generator", "https://start.pyahu.io", "the generator to ask for each project")
	agents := flag.String("agent", "claude,codex", "agents to run: claude, codex, or none to see the checks fail on the project as generated")
	conditions := flag.String("condition", "with,without", "with, without or both")
	only := flag.String("only", "", "run only this scenario")
	// Outside this repository: tools read the AGENTS.md and CLAUDE.md of every folder above the project.
	out := flag.String("out", filepath.Join(os.TempDir(), "pyahu-agenteval"), "where projects, transcripts and results.json go")
	timeout := flag.Duration("timeout", 15*time.Minute, "the most one agent run may take")
	recheck := flag.String("recheck", "", "run the checks again on the projects of an earlier run's results.json, without agents")
	judgeOn := flag.Bool("judge", false, "have a model rate each change against the scenario's checklist items")
	judgeWith := flag.String("judges", "claude:opus,codex:gpt-6-astra", "the judges, as agent:model, comma separated")
	items := flag.String("checklist", "data/checklist.yaml", "the checklist the judged items come from")
	flag.Parse()
	if *judgeOn {
		var err error
		if judgeItems, err = checklist(*items); err != nil {
			fail(err)
		}
		judges = strings.Split(*judgeWith, ",")
	}

	raw, err := os.ReadFile(*file)
	if err != nil {
		fail(err)
	}
	var s suite
	if err := yaml.Unmarshal(raw, &s); err != nil {
		fail(err)
	}
	if *recheck != "" {
		rerun(s, *recheck)
		return
	}
	stamp := time.Now().UTC().Format("20060102-150405")
	root, err := filepath.Abs(filepath.Join(*out, stamp))
	if err != nil {
		fail(err)
	}
	var results []result
	for _, sc := range s.Scenarios {
		if *only != "" && sc.ID != *only {
			continue
		}
		for _, agent := range strings.Split(*agents, ",") {
			for _, cond := range strings.Split(*conditions, ",") {
				r := run(sc, s.Preamble, agent, cond, *generator, root, *timeout)
				results = append(results, r)
				fmt.Printf("%-14s %-7s %-8s %-5v read=%-5v %-9s %4ds %s\n",
					r.Scenario, r.Agent, r.Condition, r.Passed, r.ReadGuides, score(r), r.Seconds, failed(r))
			}
		}
	}
	b, _ := json.MarshalIndent(results, "", "  ")
	if err := os.WriteFile(filepath.Join(root, "results.json"), append(b, '\n'), 0o644); err != nil {
		fail(err)
	}
	fmt.Println("results:", filepath.Join(root, "results.json"))
}

func run(sc scenario, preamble, agent, cond, generator, root string, timeout time.Duration) (r result) {
	r = result{Scenario: sc.ID, Agent: agent, Condition: cond, Checks: map[string]bool{}}
	dir := filepath.Join(root, sc.ID+"-"+agent+"-"+cond)
	r.Dir = dir
	start := time.Now()
	defer func() { r.Seconds = int(time.Since(start).Seconds()) }()
	setError := func(err error) result { r.Error = err.Error(); return r }

	if err := generate(generator, sc.Options, dir); err != nil {
		return setError(err)
	}
	if cond == "without" {
		if err := strip(dir); err != nil {
			return setError(err)
		}
	} else if cond != "with" {
		return setError(fmt.Errorf("unknown condition %q", cond))
	}
	base, err := commit(dir)
	if err != nil {
		return setError(err)
	}
	transcript, err := runAgent(agent, dir, preamble+"\n\n"+sc.Task, timeout)
	if err != nil {
		r.Error = err.Error()
	}
	r.ReadGuides = cond == "with" && strings.Contains(transcript, skillPath)
	runChecks(sc, base, &r)
	judgeRun(sc, base, &r)
	return r
}

// judgeRun rates a finished run when judging is on; a failed verdict is recorded, not fatal.
func judgeRun(sc scenario, base string, r *result) {
	if judgeItems == nil || r.Error != "" {
		return
	}
	r.Judged = map[string]map[string]verdict{}
	for _, j := range judges {
		v, err := judge(sc, r.Dir, base, judgeItems, j)
		if err != nil {
			r.Error = "judge " + j + ": " + err.Error()
			return
		}
		r.Judged[j] = v
	}
}

func runChecks(sc scenario, base string, r *result) {
	r.Checks = map[string]bool{}
	r.Passed = r.Error == ""
	for _, c := range sc.Checks {
		cmd := exec.Command("bash", "-c", c.Run)
		cmd.Dir = r.Dir
		cmd.Env = append(os.Environ(), "BASE="+base)
		ok := cmd.Run() == nil
		r.Checks[c.Name] = ok
		r.Passed = r.Passed && ok
	}
}

// score is the items each judge found met, such as "guide 3/4 3/4", or "" before a run is judged.
func score(r result) string {
	if len(r.Judged) == 0 {
		return ""
	}
	parts := []string{"guide"}
	for _, j := range judges {
		v, ok := r.Judged[j]
		if !ok {
			continue
		}
		n := 0
		for _, x := range v {
			if x.Met {
				n++
			}
		}
		parts = append(parts, fmt.Sprintf("%d/%d", n, len(v)))
	}
	return strings.Join(parts, " ")
}

// rerun applies the current checks to the projects an earlier run left, for a check that was wrong.
func rerun(s suite, file string) {
	raw, err := os.ReadFile(file)
	if err != nil {
		fail(err)
	}
	var results []result
	if err := json.Unmarshal(raw, &results); err != nil {
		fail(err)
	}
	byID := map[string]scenario{}
	for _, sc := range s.Scenarios {
		byID[sc.ID] = sc
	}
	for i := range results {
		r := &results[i]
		sc, ok := byID[r.Scenario]
		if !ok {
			continue
		}
		cmd := exec.Command("git", "rev-list", "--max-parents=0", "HEAD")
		cmd.Dir = r.Dir
		out, err := cmd.Output()
		if err != nil {
			fail(fmt.Errorf("%s: %v", r.Dir, err))
		}
		base := strings.TrimSpace(string(out))
		runChecks(sc, base, r)
		judgeRun(sc, base, r)
		fmt.Printf("%-14s %-7s %-8s %-5v read=%-5v %-9s %4ds %s\n",
			r.Scenario, r.Agent, r.Condition, r.Passed, r.ReadGuides, score(*r), r.Seconds, failed(*r))
	}
	b, _ := json.MarshalIndent(results, "", "  ")
	if err := os.WriteFile(file, append(b, '\n'), 0o644); err != nil {
		fail(err)
	}
}

// generate asks the generator for a project and unpacks its one top-level folder into dir.
func generate(generator string, options map[string]string, dir string) error {
	form := url.Values{}
	for k, v := range options {
		form.Set(k, v)
	}
	resp, err := http.PostForm(strings.TrimSuffix(generator, "/")+"/starter.zip", form)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return err
	}
	if resp.StatusCode != http.StatusOK {
		return fmt.Errorf("generator answered %s: %s", resp.Status, bytes.TrimSpace(body))
	}
	zr, err := zip.NewReader(bytes.NewReader(body), int64(len(body)))
	if err != nil {
		return err
	}
	for _, f := range zr.File {
		_, rel, found := strings.Cut(f.Name, "/")
		if !found || rel == "" || f.FileInfo().IsDir() {
			continue
		}
		target := filepath.Join(dir, filepath.FromSlash(rel))
		if !strings.HasPrefix(target, dir+string(os.PathSeparator)) {
			return fmt.Errorf("zip entry %s leaves the project", f.Name)
		}
		if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
			return err
		}
		rc, err := f.Open()
		if err != nil {
			return err
		}
		data, err := io.ReadAll(rc)
		rc.Close()
		if err != nil {
			return err
		}
		if err := os.WriteFile(target, data, f.Mode().Perm()|0o600); err != nil {
			return err
		}
	}
	return nil
}

// strip removes what ADR 0009 adds, so "without" is the project as generated before it.
func strip(dir string) error {
	if err := os.RemoveAll(filepath.Join(dir, ".agents")); err != nil {
		return err
	}
	p := filepath.Join(dir, "AGENTS.md")
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	if !section.Match(b) {
		return fmt.Errorf("AGENTS.md has no section \"Pyahu in this project\"")
	}
	return os.WriteFile(p, section.ReplaceAll(b, []byte("$1")), 0o644)
}

func commit(dir string) (string, error) {
	git := func(args ...string) (string, error) {
		cmd := exec.Command("git", append([]string{"-c", "user.name=agenteval", "-c", "user.email=agenteval@invalid"}, args...)...)
		cmd.Dir = dir
		out, err := cmd.CombinedOutput()
		if err != nil {
			return "", fmt.Errorf("git %s: %v: %s", strings.Join(args, " "), err, out)
		}
		return strings.TrimSpace(string(out)), nil
	}
	for _, args := range [][]string{{"init", "-q", "-b", "main"}, {"add", "-A"}, {"commit", "-q", "-m", "As generated"}} {
		if _, err := git(args...); err != nil {
			return "", err
		}
	}
	return git("rev-parse", "HEAD")
}

// runAgent runs one agent headless in dir and returns its transcript, which is also written next to the project.
func runAgent(agent, dir, task string, timeout time.Duration) (string, error) {
	var cmd *exec.Cmd
	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()
	switch agent {
	case "claude":
		cmd = exec.CommandContext(ctx, "claude", "-p", task,
			"--setting-sources", "project,local", "--no-session-persistence",
			"--permission-mode", "acceptEdits",
			"--allowedTools", "Read Edit Write Glob Grep Bash(git status:*) Bash(git diff:*) Bash(git log:*) Bash(ls:*) Bash(cat:*) Bash(find:*) Bash(grep:*)",
			"--output-format", "stream-json", "--verbose")
	case "none":
		// No agent: every scenario must fail at least one check on the project as generated.
		return "", nil
	case "codex":
		cmd = exec.CommandContext(ctx, "codex", "exec", "-s", "workspace-write", "--skip-git-repo-check", "--json", "-C", dir, task)
	default:
		return "", fmt.Errorf("unknown agent %q", agent)
	}
	cmd.Dir = dir
	var stdout, stderr bytes.Buffer
	cmd.Stdout, cmd.Stderr = &stdout, &stderr
	err := cmd.Run()
	logs := filepath.Dir(dir)
	name := filepath.Base(dir)
	_ = os.WriteFile(filepath.Join(logs, name+".transcript.jsonl"), stdout.Bytes(), 0o644)
	_ = os.WriteFile(filepath.Join(logs, name+".stderr.log"), stderr.Bytes(), 0o644)
	if ctx.Err() != nil {
		return stdout.String(), fmt.Errorf("%s timed out after %s", agent, timeout)
	}
	if err != nil {
		return stdout.String(), fmt.Errorf("%s: %v", agent, err)
	}
	return stdout.String(), nil
}

func failed(r result) string {
	if r.Error != "" {
		return "error: " + r.Error
	}
	var names []string
	for name, ok := range r.Checks {
		if !ok {
			names = append(names, name)
		}
	}
	if len(names) == 0 {
		return ""
	}
	return "failed: " + strings.Join(names, ", ")
}

func fail(err error) {
	fmt.Fprintln(os.Stderr, "agenteval:", err)
	os.Exit(1)
}
