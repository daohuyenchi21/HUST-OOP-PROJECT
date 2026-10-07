package com.smartexam.dao;

import java.util.List;
import java.util.Optional;

public interface GenericDao<T> {
    Optional<T> findById(long id);
    List<T> findAll();
    long create(T value);
    void delete(long id);
}
