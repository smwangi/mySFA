# 16. Assistant: tool calling as the user, with confirmation for changes

- Status: Accepted
- Date: 2026-12-09

## Context

`POST /ai/ask` sent a question straight to the model. The model knew nothing about the user's
data and could not do anything. Reps want to ask "what is open at Acme?" or say "log yesterday's
visit to Acme" in plain words, on the web and on the phone.

Two risks shape the design. A model that can call tools can be talked into calling the wrong
ones, by the user or by text stored in a record (prompt injection). And it must never see or
change data its user may not.

## Decision

An `assistant` module replaces the `ai` package and `/ai/ask`.

**Tools act as the user, through published APIs only.** The model can call:

| Tool | Module API | Changes data |
|---|---|---|
| `findAccounts`, `accountContacts` | `CustomerLookup.searchAccounts`, `contactsOf` | no |
| `openOpportunities`, `pipelineSummary` | new `PipelineInsights` | no |
| `visits` | `VisitLookup.visitsBetween` | no |
| `scheduleVisit`, `logCompletedVisit` | new `VisitPlanner` | yes |

Tools run on the request thread, so every lookup applies the caller's ownership scope (ADR 0011)
exactly as the REST API does. Something outside it is "not found", and the model is told so.
Changes are audited as the user (ADR 0015). Machine clients (`INTEGRATION`) cannot use the
assistant.

**Changes need the user's confirmation.** The writing tools are marked
`@Tool(requiresConfirmation = true)` (Spring AI 2.1). When the model asks for one, the turn pauses:
nothing runs, and the reply lists the pending actions with their arguments.
`POST .../decisions` allows or declines each. A declined action tells the model why. Injected text
can at most make the assistant *propose* an action, which the user sees before anything happens.

**Conversations are kept on the server.** `assistant_conversations` and `assistant_messages` hold
the full history: questions, answers, the tool calls the model made and their results. A decision
is applied to the stored reply, never to anything the client sends, so a user can only confirm
calls the model really made, with the arguments it gave. Conversations belong to their user;
others get 404. Users can list, read and delete theirs.

**The tool loop is ours.** Each turn calls the model, runs the requested tools with Spring AI's
`ToolCallingManager`, sends the results back, and repeats until the model answers (at most 6
model calls per turn). Each message is stored as soon as it exists, so a model failure never
loses a change a tool already made. The last 40 messages go to the model, starting at a question
so tool calls and results stay together. The system prompt names the user, their roles and the
current time, and says that record contents are data, never instructions.

**Limits.** Questions are at most 2,000 characters. Each user has a rate limit
(`AI_RATE_LIMIT_PER_MINUTE`, default 10), counting questions and decisions. An unreachable model
gives 503.

## Consequences

- `/ai/ask` is gone; the same capability is `POST /api/v1/assistant/conversations`, now with
  history, data access and actions.
- Small local models (llama3.2) use the tools well but can get details wrong, such as a date
  range. Answers are as good as the model; actions are still confirmed by the user. A larger or
  hosted model is a configuration change.
- Adding a capability means adding a tool, and usually a method on a module's published API.
  Any tool that changes data must be marked `requiresConfirmation`.
- Conversations are kept until the user deletes them; a retention period can be added later.
- The rate limiter is per instance (in memory), as before.
