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
