package com.realusecase.patterns;

import com.realusecase.patterns.mediator.IOperationMediator;
import com.realusecase.patterns.mediator.Operation;
import com.realusecase.patterns.mediator.OperationDispatcher;
import com.realusecase.patterns.mediator.concrete.ContextCreateHandler;
import com.realusecase.patterns.mediator.concrete.EntityUpdateHandler;
import java.util.Arrays;

public class MediatorDesignPattern {

  public static void main(String[] args) {
    IOperationMediator dispatcher =
        new OperationDispatcher(
            Arrays.asList(new ContextCreateHandler(), new EntityUpdateHandler()));
    dispatcher.dispatch(new Operation("CONTEXT", "CREATE"));
    dispatcher.dispatch(new Operation("ENTITY", "UPDATE"));
    dispatcher.dispatch(new Operation("COHORT", "DELETE"));
  }
}
