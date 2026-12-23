package com.aiworkflow.project;

import static com.aiworkflow.common.Requests.one;

import com.aiworkflow.common.StoredJson;
import com.aiworkflow.planning.Stage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class ProjectRepository {
    private final JdbcTemplate db;
    private final StoredJson stored;

    ProjectRepository(JdbcTemplate db, StoredJson stored) {
        this.db = db;
        this.stored = stored;
    }

    public void lock(UUID id) {
        one(db, "select id from project where id=? for update", id);
    }

    List<Map<String, Object>> projects() {
        return db.queryForList("select * from project order by created_at desc");
    }

    public void event(UUID p, Stage s, String type, Object details) {
        db.update(
                "insert into project_event(project_id,stage,type,details) values (?,?,?,?::jsonb)",
                p,
                s == null ? null : s.name(),
                type,
                stored.encode(details));
    }

    public Map<String, Object> find(UUID id) {
        return one(db, "select * from project where id=?", id);
    }

    void insert(UUID id, String name, String brief) {
        db.update("insert into project(id,name,brief) values (?,?,?)", id, name, brief);
    }

    void update(UUID id, String name, String brief, boolean changed) {
        db.update(
                "update project set name=?,brief=?,brief_version=brief_version+? where id=?",
                name,
                brief,
                changed ? 1 : 0,
                id);
    }
}
