package com.realusecase.patterns.adapter.adaptee;

public class EngineStatement {

  private final String objectName;
  private final String command;

  public EngineStatement(String objectName, String command) {
    this.objectName = objectName;
    this.command = command;
  }

  public String getObjectName() {
    return objectName;
  }

  public String getCommand() {
    return command;
  }
}
