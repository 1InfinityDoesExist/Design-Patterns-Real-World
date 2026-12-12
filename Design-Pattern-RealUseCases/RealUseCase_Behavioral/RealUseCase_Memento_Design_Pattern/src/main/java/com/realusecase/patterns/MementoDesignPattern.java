package com.realusecase.patterns;

import com.realusecase.patterns.caretaker.ReplayService;
import com.realusecase.patterns.memento.Resource;

public class MementoDesignPattern {

  public static void main(String[] args) {
    Resource resource = new Resource();
    ReplayService replayService = new ReplayService();

    resource.apply("created");
    resource.apply("updated");
    replayService.save(resource.createSnapshot());

    resource.apply("deleted");
    System.out.println("current: " + resource.getState());

    resource.restore(replayService.latest());
    System.out.println("restored: " + resource.getState());
  }
}
