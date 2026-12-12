package com.realusecase.patterns.memento;

public class AuditSnapshot {

  private final long lastEventSequence;
  private final String stateSnapshot;

  AuditSnapshot(long lastEventSequence, String stateSnapshot) {
    this.lastEventSequence = lastEventSequence;
    this.stateSnapshot = stateSnapshot;
  }

  long getLastEventSequence() {
    return lastEventSequence;
  }

  String getStateSnapshot() {
    return stateSnapshot;
  }
}
