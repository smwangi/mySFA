-- Phase 11 (ADR 0016): assistant conversations, kept server-side. The stored history is what the
-- model actually said, including the tool calls it asked for, so a call waiting for the user's
-- confirmation can only be the one the model made: users never send history back.

create table assistant_conversations (
    id                uuid          primary key,
    owner             varchar(255)  not null,      -- identity-provider subject: only they can read or continue it
    title             varchar(200)  not null,      -- the start of the first question
    awaiting_decision boolean       not null,      -- the last reply asks for actions the user must confirm or decline
    message_count     integer       not null check (message_count >= 0),
    created_at        timestamptz   not null,
    updated_at        timestamptz   not null,
    version           bigint        not null
);
create index assistant_conversations_owner on assistant_conversations (owner, id);

create table assistant_messages (
    id              uuid         primary key,
    conversation_id uuid         not null references assistant_conversations (id) on delete cascade,
    position        integer      not null check (position >= 0),
    role            varchar(20)  not null check (role in ('USER', 'ASSISTANT', 'TOOL')),
    content         text,
    tool_calls      jsonb,                         -- ASSISTANT: the tools the model asked to run
    tool_responses  jsonb,                         -- TOOL: what they returned
    created_at      timestamptz  not null,
    unique (conversation_id, position)
);
