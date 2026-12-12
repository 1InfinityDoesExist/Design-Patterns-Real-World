package com.realusecase.patterns.mediator;

public interface IOperationHandler {

  String artifactType();

  String operation();

  void handle(Operation operation);
}
