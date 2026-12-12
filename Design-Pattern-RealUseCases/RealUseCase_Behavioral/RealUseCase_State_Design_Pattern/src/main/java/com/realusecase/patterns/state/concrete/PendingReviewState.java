package com.realusecase.patterns.state.concrete;

import com.realusecase.patterns.state.IDLQState;

public class PendingReviewState implements IDLQState {

  @Override
  public String getDescription() {
    return "Waiting for manual review";
  }

  @Override
  public boolean isTerminal() {
    return false;
  }

  @Override
  public boolean canTransitionTo(IDLQState nextState) {
    return nextState instanceof PendingReviewState
        || nextState instanceof ResolvedState
        || nextState instanceof ArchivedState
        || nextState instanceof AutoRecoveredState;
  }

  @Override
  public String toString() {
    return "PENDING_REVIEW";
  }
}
