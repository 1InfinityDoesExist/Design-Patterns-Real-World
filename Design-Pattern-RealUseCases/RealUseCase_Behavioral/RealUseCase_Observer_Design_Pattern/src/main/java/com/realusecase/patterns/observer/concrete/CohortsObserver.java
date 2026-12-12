package com.realusecase.patterns.observer.concrete;

import com.realusecase.patterns.observable.DeletedInstancesEvent;
import com.realusecase.patterns.observer.IObserver;

public class CohortsObserver implements IObserver {

  private final DeletedInstancesEvent event;

  public CohortsObserver(DeletedInstancesEvent event) {
    this.event = event;
    event.addObserver(this);
  }

  @Override
  public void update() {
    System.out.println("cohorts re-evaluated for deleted: " + event.getEntityIds());
  }
}
