package com.realusecase.patterns.mediator.concrete;

import com.realusecase.patterns.mediator.IOperationHandler;
import com.realusecase.patterns.mediator.Operation;

public class EntityUpdateHandler implements IOperationHandler {

  @Override
  public String artifactType() {
    return "ENTITY";
  }

  @Override
  public String operation() {
    return "UPDATE";
  }

  @Override
  public void handle(Operation operation) {
    System.out.println("updating entity");
  }
}
