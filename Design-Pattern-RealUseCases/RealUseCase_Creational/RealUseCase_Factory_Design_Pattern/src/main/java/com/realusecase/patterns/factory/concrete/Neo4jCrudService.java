package com.realusecase.patterns.factory.concrete;

import com.realusecase.patterns.factory.DBType;
import com.realusecase.patterns.factory.ICrudService;

public class Neo4jCrudService implements ICrudService {

  @Override
  public DBType dbType() {
    return DBType.NEO4J;
  }

  @Override
  public String read(String id) {
    return "neo4j node " + id;
  }
}
