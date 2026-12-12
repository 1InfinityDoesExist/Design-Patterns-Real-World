package com.realusecase.patterns.state;

import com.realusecase.patterns.state.concrete.PendingReviewState;

public class DLQRecord {

  private final String id;
  private IDLQState state = new PendingReviewState();

  public DLQRecord(String id) {
    this.id = id;
  }

  public String getId() {
    return id;
  }

  public IDLQState getState() {
    return state;
  }

  public void transitionTo(IDLQState nextState) {
    if (!state.canTransitionTo(nextState)) {
      throw new IllegalStateException(
          "Illegal DLQ status transition: " + state + " -> " + nextState);
    }
    state = nextState;
  }
}
