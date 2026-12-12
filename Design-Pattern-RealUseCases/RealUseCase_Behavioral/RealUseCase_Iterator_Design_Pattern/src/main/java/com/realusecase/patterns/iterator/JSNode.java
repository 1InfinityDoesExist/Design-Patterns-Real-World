package com.realusecase.patterns.iterator;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class JSNode {

  private final String functionId;
  private final List<JSNode> children = new ArrayList<>();

  public JSNode(String functionId) {
    this.functionId = functionId;
  }

  public JSNode addChild(JSNode child) {
    children.add(child);
    return this;
  }

  public String getFunctionId() {
    return functionId;
  }

  public List<JSNode> getChildren() {
    return children;
  }

  public Iterator<Set<String>> levelOrderIterator() {
    return new JSNodeIterator(this);
  }
}
