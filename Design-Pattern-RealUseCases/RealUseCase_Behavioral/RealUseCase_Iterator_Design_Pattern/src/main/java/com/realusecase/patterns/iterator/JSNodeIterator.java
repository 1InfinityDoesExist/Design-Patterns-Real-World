package com.realusecase.patterns.iterator;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class JSNodeIterator implements Iterator<Set<String>> {

  private List<JSNode> currentLevel;

  public JSNodeIterator(JSNode root) {
    this.currentLevel = new ArrayList<>();
    this.currentLevel.add(root);
  }

  @Override
  public boolean hasNext() {
    return !currentLevel.isEmpty();
  }

  @Override
  public Set<String> next() {
    Set<String> ids = new LinkedHashSet<>();
    List<JSNode> nextLevel = new ArrayList<>();
    for (JSNode node : currentLevel) {
      ids.add(node.getFunctionId());
      nextLevel.addAll(node.getChildren());
    }
    currentLevel = nextLevel;
    return ids;
  }
}
