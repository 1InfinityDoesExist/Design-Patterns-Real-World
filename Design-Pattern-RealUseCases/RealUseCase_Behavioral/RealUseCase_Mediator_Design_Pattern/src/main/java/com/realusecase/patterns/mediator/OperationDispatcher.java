package com.realusecase.patterns.mediator;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class OperationDispatcher implements IOperationMediator {

  private final Map<String, IOperationHandler> handlers;

  public OperationDispatcher(List<? extends IOperationHandler> handlerList) {
    this.handlers =
        handlerList.stream()
            .collect(
                Collectors.toMap(
                    handler -> key(handler.artifactType(), handler.operation()),
                    Function.identity(),
                    (a, b) -> b));
  }

  private static String key(String artifactType, String operation) {
    return artifactType + "#" + operation;
  }

  @Override
  public void dispatch(Operation operation) {
    IOperationHandler handler =
        handlers.get(key(operation.getArtifactType(), operation.getOperation()));
    if (handler == null) {
      System.out.println(
          "no handler for " + key(operation.getArtifactType(), operation.getOperation()));
      return;
    }
    handler.handle(operation);
  }
}
