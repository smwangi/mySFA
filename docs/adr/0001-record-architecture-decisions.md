# 1. Record architecture decisions

- Status: Accepted
- Date: 2026-12-08

## Context

mySFA is being restructured from a 2017 CRUD codebase into a domain-driven modular monolith over
several pull requests. The reasoning behind each choice must outlive the pull request that made it.

## Decision

Record every architecturally significant decision as an ADR in `docs/adr/`, numbered
sequentially, with the sections Context, Decision and Consequences. Accepted ADRs are not edited;
a new ADR supersedes an old one.

## Consequences

Reviewers can check changes against recorded decisions, and new contributors can learn why the
code looks the way it does without reconstructing history from commits.
