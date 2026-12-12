package com.realusecase.patterns;

import com.realusecase.patterns.observable.DeletedInstancesEvent;
import com.realusecase.patterns.observer.concrete.CohortsObserver;
import com.realusecase.patterns.observer.concrete.ContextObserver;
import java.util.Arrays;

public class ObserverDesignPattern {

  public static void main(String[] args) {
    DeletedInstancesEvent event = new DeletedInstancesEvent();
    new CohortsObserver(event);
    new ContextObserver(event);
    event.setEntityIds(Arrays.asList("e1", "e2"));
  }
}
