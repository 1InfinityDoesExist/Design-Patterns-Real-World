package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class ArchivedState implements IDLQState {

  @Override
  public String getDescription() {
    return "Archived without resolution";
  }

  @Override
  public boolean isTerminal() {
    return true;
  }

  @Override
  public boolean canTransitionTo(IDLQState nextState) {
    return nextState instanceof ArchivedState;
  }

  @Override
  public String toString() {
    return "ARCHIVED";
  }
}
