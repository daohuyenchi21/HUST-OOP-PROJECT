package com.smartexam.dao;

import com.smartexam.model.LearningMaterial;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public final class MaterialDao {
    private final Database database;
    public MaterialDao(Database database) { this.database = database; }
    public long create(LearningMaterial material) {
        return database.use(c -> { try(PreparedStatement s=c.prepareStatement("INSERT INTO materials(topic_id,title,file_path) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS)){s.setLong(1,material.topicId());s.setString(2,material.title());s.setString(3,material.filePath());s.executeUpdate();try(ResultSet r=s.getGeneratedKeys()){r.next();return r.getLong(1);}}});
    }
}
