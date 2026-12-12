package com.realusecase.patterns.abstractfactory;

public class DataOperationModel {

  private final String entityId;

  public DataOperationModel(String entityId) {
    this.entityId = entityId;
  }

  public String getEntityId() {
    return entityId;
  }
}
