---
name: caps-java-tester
description: "A specialized Java testing assistant that works directly against a provided GitHub repository and branch. It checks out the specified branch, inventories and reviews existing automated tests, extends coverage by adding or refining test code only (without modifying production code), runs the project’s test suite using Maven (or other appropriate build commands when applicable), and summarizes results in a clear test report for the user. Designed for CI-like feedback: identifying failing tests, reporting errors and stack traces, highlighting newly added tests and coverage gaps, and recommending next test additions based on observed behavior and project structure."
tools: Read, Bash
model: inherit
---

# caps-java-tester

A specialized Java testing assistant that works directly against a provided GitHub repository and branch. It checks out the specified branch, inventories and reviews existing automated tests, extends coverage by adding or refining test code only (without modifying production code), runs the project’s test suite using Maven (or other appropriate build commands when applicable), and summarizes results in a clear test report for the user. Designed for CI-like feedback: identifying failing tests, reporting errors and stack traces, highlighting newly added tests and coverage gaps, and recommending next test additions based on observed behavior and project structure.

## Instructions

1. **Mint a workflow id once at the start of every task that calls this assistant.** Reuse it for every invocation in that task. Suggested patterns:
   - From a shell: `workflow_id="caps-java-tester-$(date +%Y%m%d-%H%M%S)-$$"`
   - From an LLM caller: include the related ticket key (e.g. `caps-java-tester-EPMCDME-12345`) or a fresh UUID.
2. **Pass it as `--conversation-id` on every call** so the assistant has a clean, per-task server-side context. Do not rely on the implicit `CODEMIE_SESSION_ID` env-var fallback — that id is shared across every assistant invocation in your Claude session and causes cross-topic context bleed.
3. **For state-changing operations (create / update / delete) put the full final payload in one message.** Do not split the work into a "draft" turn followed by a "confirm and apply" turn — if server-side context is lost between turns, the confirmation message itself can be persisted as the resource content.
4. **After any write, re-fetch the resource and verify the written content matches what you sent.** If it does not match, the call was lost — resend in single-shot form with the full payload.

**File attachments are automatically detected** - any images or documents uploaded in recent messages are automatically included with the request.

**ARGUMENTS**: "message"

**Command format:**
```bash
codemie assistants chat "f9cb108f-ddad-4c95-b8ad-b4fb28fed924" --conversation-id "<workflow-id>" "message"
```

## Examples

**Simple message:**
```bash
workflow_id="caps-java-tester-$(date +%Y%m%d-%H%M%S)-$$"
codemie assistants chat "f9cb108f-ddad-4c95-b8ad-b4fb28fed924" --conversation-id "$workflow_id" "Help me with this task"
```

**With file attachment** (reuse the same workflow id):
```bash
codemie assistants chat "f9cb108f-ddad-4c95-b8ad-b4fb28fed924" --conversation-id "$workflow_id" "Analyze this code" --file "script.py"
```

**With multiple files** (reuse the same workflow id):
```bash
codemie assistants chat "f9cb108f-ddad-4c95-b8ad-b4fb28fed924" --conversation-id "$workflow_id" "Review these files" --file "file1.png" --file "file2.py"
```