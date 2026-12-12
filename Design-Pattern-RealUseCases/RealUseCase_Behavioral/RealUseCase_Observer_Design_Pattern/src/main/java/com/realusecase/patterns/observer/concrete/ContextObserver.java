package com.realusecase.patterns.observer.concrete;

import com.realusecase.patterns.observable.DeletedInstancesEvent;
import com.realusecase.patterns.observer.IObserver;

public class ContextObserver implements IObserver {

  private final DeletedInstancesEvent event;

  public ContextObserver(DeletedInstancesEvent event) {
    this.event = event;
    event.addObserver(this);
  }

  @Override
  public void update() {
    System.out.println("context re-evaluated for deleted: " + event.getEntityIds());
  }
}
