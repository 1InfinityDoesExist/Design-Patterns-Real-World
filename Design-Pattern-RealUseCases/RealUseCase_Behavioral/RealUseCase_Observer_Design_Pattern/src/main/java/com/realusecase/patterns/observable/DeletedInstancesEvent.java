package com.realusecase.patterns.observable;

import com.realusecase.patterns.observer.IObserver;
import java.util.ArrayList;
import java.util.List;

public class DeletedInstancesEvent implements IObservable {

  private final List<IObserver> observers = new ArrayList<>();
  private List<String> entityIds;

  @Override
  public void addObserver(IObserver observer) {
    observers.add(observer);
  }

  @Override
  public void removeObserver(IObserver observer) {
    observers.remove(observer);
  }

  @Override
  public void notifyObservers() {
    for (IObserver observer : observers) {
      observer.update();
    }
  }

  public void setEntityIds(List<String> entityIds) {
    this.entityIds = entityIds;
    notifyObservers();
  }

  public List<String> getEntityIds() {
    return entityIds;
  }
}
