package com.aiworkflow.execution;

import static com.aiworkflow.common.Requests.one;

import com.aiworkflow.common.StoredJson;
import com.aiworkflow.llm.LlmGateway;
import com.aiworkflow.planning.Stage;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class ExecutionRepository {
    private final JdbcTemplate db;
    private final StoredJson stored;

    ExecutionRepository(JdbcTemplate db, StoredJson stored) {
        this.db = db;
        this.stored = stored;
    }

    UUID claim() {
        var rows =
                db.queryForList(
                        "select id from execution where parent_id is null and status='QUEUED' order"
                                + " by created_at limit 1 for update skip locked");
        if (rows.isEmpty()) {
            return null;
        }
        UUID id = (UUID) rows.getFirst().get("id");
        db.update("update execution set status='RUNNING',started_at=now() where id=?", id);
        return id;
    }

    void recover() {
        db.update(
                "update execution set status='FAILED',error='Interrupted by"
                        + " restart',finished_at=now() where status='RUNNING'");
    }

    Map<String, Object> run(UUID id) {
        var r =
                one(
                        db,
                        "select id,project_id,stage,parent_id,status,agent_snapshot::text"
                            + " agent_snapshot,context::text context,output::text"
                            + " output,error,input_tokens,output_tokens,published,created_at,started_at,finished_at"
                            + " from execution where id=?",
                        id);
        for (String k : List.of("agent_snapshot", "context", "output")) {
            r.put(k, stored.parse(r.get(k)));
        }
        return r;
    }

    List<Map<String, Object>> runs(UUID p) {
        return db.queryForList(
                "select"
                    + " id,stage,parent_id,status,error,published,input_tokens,output_tokens,created_at,finished_at"
                    + " from execution where project_id=? order by created_at desc",
                p);
    }

    UUID child(UUID p, Stage s, UUID parent, JsonNode agent, JsonNode c) {
        UUID id = UUID.randomUUID();
        db.update(
                "insert into"
                    + " execution(id,project_id,stage,parent_id,status,agent_snapshot,context,started_at)"
                    + " values (?,?,?,?,'RUNNING',?::jsonb,?::jsonb,now())",
                id,
                p,
                s.name(),
                parent,
                stored.encode(agent),
                stored.encode(c));
        return id;
    }

    void finishChild(UUID id, LlmGateway.Result r) {
        db.update(
                "update execution set"
                    + " status='SUCCEEDED',output=?::jsonb,input_tokens=?,output_tokens=?,finished_at=now()"
                    + " where id=?",
                stored.encode(r.content()),
                r.inputTokens(),
                r.outputTokens(),
                id);
    }

    void fail(UUID id, String message) {
        db.update(
                "update execution set status='FAILED',error=?,finished_at=now() where id=? and"
                        + " status='RUNNING'",
                message,
                id);
    }

    boolean active(UUID p) {
        return db.queryForObject(
                        "select count(*) from execution where project_id=? and parent_id is null"
                                + " and status in ('QUEUED','RUNNING')",
                        Integer.class,
                        p)
                > 0;
    }

    UUID enqueue(UUID p, Stage s, Map<String, Object> primary, JsonNode c) {
        UUID id = UUID.randomUUID();
        db.update(
                "insert into execution(id,project_id,stage,status,agent_snapshot,context) values"
                        + " (?,?,?,'QUEUED',?::jsonb,?::jsonb)",
                id,
                p,
                s.name(),
                stored.encode(primary),
                stored.encode(c));
        return id;
    }

    boolean cancel(UUID id) {
        return db.update(
                        "update execution set status='CANCELED',finished_at=now() where id=? and"
                                + " parent_id is null and status='QUEUED'",
                        id)
                > 0;
    }

    void finish(UUID id, LlmGateway.Result r, boolean valid, String detail) {
        db.update(
                "update execution set status='SUCCEEDED',"
                    + " output=?::jsonb,input_tokens=?,output_tokens=?,published=?,error=?,finished_at=now()"
                    + " where id=?",
                stored.encode(r.content()),
                r.inputTokens(),
                r.outputTokens(),
                valid,
                detail,
                id);
    }
}
