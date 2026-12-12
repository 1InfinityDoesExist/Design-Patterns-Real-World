package com.realusecase.patterns.observable;

import com.realusecase.patterns.observer.IObserver;

public interface IObservable {

  void addObserver(IObserver observer);

  void removeObserver(IObserver observer);

  void notifyObservers();
}
