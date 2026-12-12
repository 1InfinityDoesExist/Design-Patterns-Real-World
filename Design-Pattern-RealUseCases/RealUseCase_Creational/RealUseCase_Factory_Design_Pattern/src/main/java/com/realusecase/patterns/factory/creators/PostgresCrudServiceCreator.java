package com.realusecase.patterns.factory.creators;

import com.realusecase.patterns.factory.AbstractCrudServiceCreator;
import com.realusecase.patterns.factory.ICrudService;
import com.realusecase.patterns.factory.concrete.PostgresCrudService;

public class PostgresCrudServiceCreator extends AbstractCrudServiceCreator {

  @Override
  public ICrudService createCrudService() {
    return new PostgresCrudService();
  }
}
