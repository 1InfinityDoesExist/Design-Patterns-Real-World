package com.realusecase.patterns.caretaker;

import com.realusecase.patterns.memento.AuditSnapshot;
import java.util.ArrayList;
import java.util.List;

public class ReplayService {

  private final List<AuditSnapshot> snapshots = new ArrayList<>();

  public void save(AuditSnapshot snapshot) {
    snapshots.add(snapshot);
  }

  public AuditSnapshot latest() {
    return snapshots.get(snapshots.size() - 1);
  }
}
