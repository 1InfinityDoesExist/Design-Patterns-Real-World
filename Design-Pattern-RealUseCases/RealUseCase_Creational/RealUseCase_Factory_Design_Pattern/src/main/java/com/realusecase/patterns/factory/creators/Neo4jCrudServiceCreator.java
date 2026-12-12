package com.realusecase.patterns.factory.creators;

import com.realusecase.patterns.factory.AbstractCrudServiceCreator;
import com.realusecase.patterns.factory.ICrudService;
import com.realusecase.patterns.factory.concrete.Neo4jCrudService;

public class Neo4jCrudServiceCreator extends AbstractCrudServiceCreator {

  @Override
  public ICrudService createCrudService() {
    return new Neo4jCrudService();
  }
}
