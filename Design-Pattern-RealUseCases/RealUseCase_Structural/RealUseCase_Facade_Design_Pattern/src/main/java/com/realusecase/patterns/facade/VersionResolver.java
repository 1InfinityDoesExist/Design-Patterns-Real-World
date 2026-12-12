package com.realusecase.patterns.facade;

public class VersionResolver {

  public String resolve(String schemaId) {
    return schemaId + "-v1";
  }
}
