package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class AutoRecoveredState implements IDLQState {

  @Override
  public String getDescription() {
    return "Automatically recovered";
  }

  @Override
  public boolean isTerminal() {
    return true;
  }

  @Override
  public boolean canTransitionTo(IDLQState nextState) {
    return nextState instanceof AutoRecoveredState;
  }

  @Override
  public String toString() {
    return "AUTO_RECOVERED";
  }
}
