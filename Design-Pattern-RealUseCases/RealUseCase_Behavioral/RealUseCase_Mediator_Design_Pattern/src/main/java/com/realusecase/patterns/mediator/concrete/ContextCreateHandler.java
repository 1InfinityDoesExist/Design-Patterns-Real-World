package com.realusecase.patterns.mediator.concrete;

import com.realusecase.patterns.mediator.IOperationHandler;
import com.realusecase.patterns.mediator.Operation;

public class ContextCreateHandler implements IOperationHandler {

  @Override
  public String artifactType() {
    return "CONTEXT";
  }

  @Override
  public String operation() {
    return "CREATE";
  }

  @Override
  public void handle(Operation operation) {
    System.out.println("creating context");
  }
}
