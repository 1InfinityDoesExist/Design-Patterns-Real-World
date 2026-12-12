package com.realusecase.patterns.state;

public interface IDLQState {

  String getDescription();

  boolean isTerminal();

  boolean canTransitionTo(IDLQState nextState);
}
