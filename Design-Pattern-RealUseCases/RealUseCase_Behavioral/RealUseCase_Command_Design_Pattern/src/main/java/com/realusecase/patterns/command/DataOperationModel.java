package com.realusecase.patterns.command;

public class DataOperationModel {

  private final String schemaId;

  public DataOperationModel(String schemaId) {
    this.schemaId = schemaId;
  }

  public String getSchemaId() {
    return schemaId;
  }
}
