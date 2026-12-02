package com.smartexam.dao;

import com.smartexam.model.Tag;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class TagDao implements GenericDao<Tag> {
    private final Database database;
    public TagDao(Database database) { this.database = database; }

    @Override public Optional<Tag> findById(long id) { return database.use(c -> { try (PreparedStatement s=c.prepareStatement("SELECT * FROM tags WHERE id=?")) { s.setLong(1,id); try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(map(r)):Optional.empty();}}}); }
    public Optional<Tag> findByName(String name) { return database.use(c -> { try (PreparedStatement s=c.prepareStatement("SELECT * FROM tags WHERE name=?")) { s.setString(1,normalize(name)); try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(map(r)):Optional.empty();}}}); }
    @Override public List<Tag> findAll() { return database.use(c -> { List<Tag> values=new ArrayList<>(); try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT * FROM tags ORDER BY type,name")){while(r.next())values.add(map(r));} return values;}); }
    @Override public long create(Tag value) { return database.use(c -> ensure(c, value.name(), value.type())); }
    public void update(long id,String name,String type){database.use(c->{try(PreparedStatement s=c.prepareStatement("UPDATE tags SET name=?,type=? WHERE id=?")){s.setString(1,normalize(name));s.setString(2,type.toUpperCase(Locale.ROOT));s.setLong(3,id);if(s.executeUpdate()==0)throw new IllegalArgumentException("Không tìm thấy tag");return null;}});}
    public long ensure(java.sql.Connection c, String name, String type) throws java.sql.SQLException {
        String normalized=normalize(name);
        try(PreparedStatement s=c.prepareStatement("INSERT INTO tags(name,type) VALUES(?,?) ON CONFLICT DO NOTHING")){s.setString(1,normalized);s.setString(2,type.toUpperCase(Locale.ROOT));s.executeUpdate();}
        try(PreparedStatement s=c.prepareStatement("SELECT id FROM tags WHERE name=?")){s.setString(1,normalized);try(ResultSet r=s.executeQuery()){r.next();return r.getLong(1);}}
    }
    @Override public void delete(long id) { database.use(c -> {try(PreparedStatement s=c.prepareStatement("DELETE FROM tags WHERE id=?")){s.setLong(1,id);s.executeUpdate();return null;}}); }
    private String normalize(String name){return name.trim().toLowerCase(Locale.ROOT);}
    private Tag map(ResultSet r)throws java.sql.SQLException{return new Tag(r.getLong("id"),r.getString("name"),r.getString("type"));}
}
