package com.aiworkflow.agent;

import static com.aiworkflow.common.Requests.one;

import com.aiworkflow.planning.Stage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class AgentRepository {
    private final JdbcTemplate db;

    AgentRepository(JdbcTemplate db) {
        this.db = db;
    }

    List<Map<String, Object>> agents() {
        return db.queryForList("select * from agent order by stage,role,name");
    }

    Map<String, Object> find(Object id) {
        return one(db, "select * from agent where id=?", id);
    }

    Map<String, Object> primary(Stage stage) {
        return one(db, "select * from agent where stage=? and role='PRIMARY'", stage.name());
    }

    void update(UUID id, String name, String prompt, String model, boolean enabled, UUID reviewer) {
        db.update(
                "update agent set name=?,prompt=?,model=?,enabled=?,reviewer_id=? where id=?",
                name,
                prompt,
                model == null ? "" : model,
                enabled,
                reviewer,
                id);
    }

    void insert(UUID id, Stage s, String name, String prompt, String model) {
        db.update(
                "insert into agent(id,stage,role,name,prompt,model) values (?,?,'REVIEWER',?,?,?)",
                id,
                s.name(),
                name,
                prompt,
                model == null ? "" : model);
    }
}
