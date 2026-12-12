package com.realusecase.patterns;

import com.realusecase.patterns.state.DLQRecord;
import com.realusecase.patterns.state.concrete.ArchivedState;
import com.realusecase.patterns.state.concrete.PendingReviewState;

public class StateDesignPattern {

  public static void main(String[] args) {
    DLQRecord record = new DLQRecord("dlq-1");
    System.out.println(record.getId() + " status: " + record.getState());

    record.transitionTo(new ArchivedState());
    System.out.println("after archive: " + record.getState());

    try {
      record.transitionTo(new PendingReviewState());
    } catch (IllegalStateException e) {
      System.out.println("rejected: " + e.getMessage());
    }

    record.transitionTo(new ArchivedState());
    System.out.println("self transition ok: " + record.getState());
    System.out.println(
        "PENDING_REVIEW terminal: "
            + new PendingReviewState().isTerminal()
            + ", ARCHIVED terminal: "
            + new ArchivedState().isTerminal());
  }
}
