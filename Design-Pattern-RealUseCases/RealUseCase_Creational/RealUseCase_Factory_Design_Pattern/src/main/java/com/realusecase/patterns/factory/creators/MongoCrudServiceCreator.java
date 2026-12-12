package com.realusecase.patterns.factory.creators;

import com.realusecase.patterns.factory.AbstractCrudServiceCreator;
import com.realusecase.patterns.factory.ICrudService;
import com.realusecase.patterns.factory.concrete.MongoCrudService;

public class MongoCrudServiceCreator extends AbstractCrudServiceCreator {

  @Override
  public ICrudService createCrudService() {
    return new MongoCrudService();
  }
}
