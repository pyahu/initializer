package main

import (
	"os"
	"path/filepath"
	"strings"
	"testing"

	"go.yaml.in/yaml/v3"
)

// "without" is the project as generated before ADR 0009: no skill folder and no section, the rest untouched.
func TestStripRemovesTheSectionAndTheSkill(t *testing.T) {
	dir := t.TempDir()
	agents := "# Working in this repository\n\nIntro.\n\n## Pyahu in this project\n\n- The guides.\n\n## Where things are\n\nA table.\n"
	if err := os.WriteFile(filepath.Join(dir, "AGENTS.md"), []byte(agents), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := os.MkdirAll(filepath.Join(dir, skillPath), 0o755); err != nil {
		t.Fatal(err)
	}
	if err := strip(dir); err != nil {
		t.Fatal(err)
	}
	got, _ := os.ReadFile(filepath.Join(dir, "AGENTS.md"))
	if want := "# Working in this repository\n\nIntro.\n\n## Where things are\n\nA table.\n"; string(got) != want {
		t.Fatalf("AGENTS.md after strip:\n%s", got)
	}
	if _, err := os.Stat(filepath.Join(dir, ".agents")); !os.IsNotExist(err) {
		t.Fatalf(".agents still there: %v", err)
	}
	if err := strip(dir); err == nil || !strings.Contains(err.Error(), "no section") {
		t.Fatalf("a project without the section must be refused, got %v", err)
	}
}

// Every scenario has a unique id, a project name, a task and checks.
func TestScenariosAreWellFormed(t *testing.T) {
	raw, err := os.ReadFile("../../evals/agents/scenarios.yaml")
	if err != nil {
		t.Fatal(err)
	}
	var s suite
	if err := yaml.Unmarshal(raw, &s); err != nil {
		t.Fatal(err)
	}
	if s.Preamble == "" || len(s.Scenarios) == 0 {
		t.Fatal("no preamble or no scenarios")
	}
	seen := map[string]bool{}
	for _, sc := range s.Scenarios {
		if sc.ID == "" || seen[sc.ID] || sc.Task == "" || len(sc.Checks) == 0 || sc.Options["name"] == "" {
			t.Errorf("scenario %q: needs a unique id, a name option, a task and checks", sc.ID)
		}
		seen[sc.ID] = true
	}
}

// A judge rates code and configuration, not the guide steps a comment names.
func TestWithoutCommentsDropsCommentLines(t *testing.T) {
	diff := "+++ b/A.java\n+// caching guide, step 3\n+    cache.put(key, value);\n+  # step 7\n+  timeout: 200ms\n- * old doc\n context\n"
	got := withoutComments(diff)
	want := "+++ b/A.java\n+    cache.put(key, value);\n+  timeout: 200ms\n context\n"
	if got != want {
		t.Fatalf("got:\n%s", got)
	}
}

// Every judged item of a scenario exists in the checklist.
func TestJudgedItemsExist(t *testing.T) {
	items, err := checklist("../../data/checklist.yaml")
	if err != nil {
		t.Fatal(err)
	}
	raw, _ := os.ReadFile("../../evals/agents/scenarios.yaml")
	var s suite
	if err := yaml.Unmarshal(raw, &s); err != nil {
		t.Fatal(err)
	}
	for _, sc := range s.Scenarios {
		for _, id := range sc.Judge {
			if items[id] == "" {
				t.Errorf("scenario %s judges %s, which is not in data/checklist.yaml", sc.ID, id)
			}
		}
	}
}

// Guide citations left in code or configuration do not reach a judge.
func TestCitationsAreRemoved(t *testing.T) {
	in := "+  timeout: 200ms (caching guide, step 7)\n+  SET LOCAL lock_timeout -- database guide, step 7 and 8\n+ String why = \"CACHE-05\";\n"
	got := citation.ReplaceAllString(in, "")
	for _, bad := range []string{"guide", "CACHE-05"} {
		if strings.Contains(got, bad) {
			t.Fatalf("%q left in:\n%s", bad, got)
		}
	}
	if !strings.Contains(got, "timeout: 200ms") || !strings.Contains(got, "SET LOCAL lock_timeout") {
		t.Fatalf("code removed:\n%s", got)
	}
}
