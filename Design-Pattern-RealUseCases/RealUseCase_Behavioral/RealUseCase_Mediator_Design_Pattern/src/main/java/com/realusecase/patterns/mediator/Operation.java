package com.realusecase.patterns.mediator;

public class Operation {

  private final String artifactType;
  private final String operation;

  public Operation(String artifactType, String operation) {
    this.artifactType = artifactType;
    this.operation = operation;
  }

  public String getArtifactType() {
    return artifactType;
  }

  public String getOperation() {
    return operation;
  }
}
