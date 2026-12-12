package com.realusecase.patterns.memento;

public class Resource {

  private String state = "";
  private long eventSequence = 0;

  public void apply(String event) {
    state = state.isEmpty() ? event : state + "," + event;
    eventSequence++;
  }

  public AuditSnapshot createSnapshot() {
    return new AuditSnapshot(eventSequence, state);
  }

  public void restore(AuditSnapshot snapshot) {
    this.state = snapshot.getStateSnapshot();
    this.eventSequence = snapshot.getLastEventSequence();
  }

  public String getState() {
    return state;
  }
}
