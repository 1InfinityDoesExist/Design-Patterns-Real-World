package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class ResolvedState implements IDLQState {

  @Override
  public String getDescription() {
    return "Successfully resolved";
  }

  @Override
  public boolean isTerminal() {
    return true;
  }

  @Override
  public boolean canTransitionTo(IDLQState nextState) {
    return nextState instanceof ResolvedState;
  }

  @Override
  public String toString() {
    return "RESOLVED";
  }
}
