package com.realusecase.patterns;

import com.realusecase.patterns.iterator.JSNode;
import java.util.Iterator;
import java.util.Set;

public class IteratorDesignPattern {

  public static void main(String[] args) {
    JSNode root = new JSNode("root");
    root.addChild(new JSNode("a").addChild(new JSNode("a1")));
    root.addChild(new JSNode("b"));

    Iterator<Set<String>> iterator = root.levelOrderIterator();
    while (iterator.hasNext()) {
      System.out.println("level: " + iterator.next());
    }
  }
}
