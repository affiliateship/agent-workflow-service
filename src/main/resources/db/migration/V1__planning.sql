create table project (
 id uuid primary key, name text not null, brief text not null,
 brief_version integer not null default 1, created_at timestamptz not null default now()
);
create table agent (
 id uuid primary key, stage text not null, role text not null check(role in ('PRIMARY','REVIEWER')),
 name text not null, prompt text not null, model text not null default '',
 enabled boolean not null default true, reviewer_id uuid references agent(id)
);
create unique index one_primary on agent(stage) where role='PRIMARY';
create table artifact (
 project_id uuid references project(id), stage text, current_id uuid, approved_id uuid,
 stale boolean not null default false, primary key(project_id,stage)
);
create table revision (
 id uuid primary key, project_id uuid not null, stage text not null, number integer not null,
 content jsonb not null, sources jsonb not null, author text not null, run_id uuid,
 created_at timestamptz not null default now(), unique(project_id,stage,number),
 foreign key(project_id,stage) references artifact(project_id,stage)
);
create table execution (
 id uuid primary key, project_id uuid not null references project(id), stage text not null,
 parent_id uuid references execution(id), status text not null,
 agent_snapshot jsonb not null, context jsonb not null, output jsonb,
 error text, input_tokens integer, output_tokens integer,
 published boolean not null default false, created_at timestamptz not null default now(),
 started_at timestamptz, finished_at timestamptz
);
create unique index one_active on execution(project_id) where parent_id is null and status in ('QUEUED','RUNNING');
create table project_event (
 id bigserial primary key, project_id uuid not null references project(id),
 stage text, type text not null, details jsonb not null, created_at timestamptz not null default now()
);
insert into agent(id,stage,role,name,prompt,enabled) values
 ('10000000-0000-0000-0000-000000000001','REQUIREMENTS','PRIMARY','Product Manager','Turn the brief into specific product requirements. Identify assumptions.',true),
 ('10000000-0000-0000-0000-000000000002','TECHNICAL_PLAN','PRIMARY','Technical Architect','Propose a minimal architecture and explain technical choices.',true),
 ('10000000-0000-0000-0000-000000000003','STORIES','PRIMARY','Story Planner','Produce small implementable stories with testable acceptance criteria.',true),
 ('20000000-0000-0000-0000-000000000001','REQUIREMENTS','REVIEWER','Requirements Reviewer','Identify ambiguities and coverage gaps.',true),
 ('20000000-0000-0000-0000-000000000002','TECHNICAL_PLAN','REVIEWER','Architecture Reviewer','Identify feasibility and reliability risks.',true),
 ('20000000-0000-0000-0000-000000000003','STORIES','REVIEWER','Backlog Reviewer','Identify missing coverage and bad dependencies.',true);
update agent set reviewer_id='20000000-0000-0000-0000-000000000001' where id='10000000-0000-0000-0000-000000000001';
update agent set reviewer_id='20000000-0000-0000-0000-000000000002' where id='10000000-0000-0000-0000-000000000002';
update agent set reviewer_id='20000000-0000-0000-0000-000000000003' where id='10000000-0000-0000-0000-000000000003';
