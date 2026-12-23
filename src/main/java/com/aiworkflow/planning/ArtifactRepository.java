package com.aiworkflow.planning;

import static com.aiworkflow.common.Requests.one;

import com.aiworkflow.common.StoredJson;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class ArtifactRepository {
    private final JdbcTemplate db;
    private final StoredJson stored;

    ArtifactRepository(JdbcTemplate db, StoredJson stored) {
        this.db = db;
        this.stored = stored;
    }

    Map<String, Object> artifact(UUID id, Stage s) {
        return one(db, "select * from artifact where project_id=? and stage=?", id, s.name());
    }

    Map<String, Object> revision(UUID id) {
        var r =
                one(
                        db,
                        "select id,project_id,stage,number,content::text content,sources::text"
                                + " sources,author,run_id,created_at from revision where id=?",
                        id);
        r.put("content", stored.parse(r.get("content")));
        r.put("sources", stored.parse(r.get("sources")));
        return r;
    }

    List<Map<String, Object>> revisions(UUID p, Stage s) {
        return db.queryForList(
                "select id,number,author,run_id,created_at from revision where project_id=? and"
                        + " stage=? order by number desc",
                p,
                s.name());
    }

    void invalidate(UUID p, Stage s) {
        for (Stage x : Stage.values()) {
            if (x.ordinal() > s.ordinal()) {
                db.update(
                        "update artifact set approved_id=null,stale=(current_id is not null) where"
                                + " project_id=? and stage=?",
                        p,
                        x.name());
            }
        }
    }

    public void initialize(UUID id) {
        for (Stage s : Stage.values()) {
            db.update("insert into artifact(project_id,stage) values (?,?)", id, s.name());
        }
    }

    public void invalidateAll(UUID id) {
        db.update(
                "update artifact set approved_id=null, stale=(current_id is not null) where"
                        + " project_id=?",
                id);
    }

    void approve(UUID p, Stage s, UUID id) {
        db.update(
                "update artifact set approved_id=? where project_id=? and stage=?",
                id,
                p,
                s.name());
    }

    void insert(UUID id, UUID p, Stage s, JsonNode doc, JsonNode sources, String author, UUID run) {
        Integer n =
                db.queryForObject(
                        "select coalesce(max(number),0)+1 from revision where project_id=? and"
                                + " stage=?",
                        Integer.class,
                        p,
                        s.name());
        db.update(
                "insert into revision(id,project_id,stage,number,content,sources,author,run_id)"
                        + " values (?,?,?,?,?::jsonb,?::jsonb,?,?)",
                id,
                p,
                s.name(),
                n,
                stored.encode(doc),
                stored.encode(sources),
                author,
                run);
        db.update(
                "update artifact set current_id=?,approved_id=null,stale=false where project_id=?"
                        + " and stage=?",
                id,
                p,
                s.name());
    }
}
