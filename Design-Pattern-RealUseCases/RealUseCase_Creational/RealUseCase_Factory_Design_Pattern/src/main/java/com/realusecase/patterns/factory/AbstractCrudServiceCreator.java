package com.realusecase.patterns.factory;

public abstract class AbstractCrudServiceCreator {

  public abstract ICrudService createCrudService();

  public String fetch(String id) {
    ICrudService crudService = createCrudService();
    return crudService.read(id);
  }
}
