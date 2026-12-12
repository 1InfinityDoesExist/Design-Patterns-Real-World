package com.realusecase.patterns;

import com.realusecase.patterns.prototype.CloningService;
import com.realusecase.patterns.prototype.EntitySchema;
import java.util.ArrayList;
import java.util.Arrays;

public class PrototypeDesignPattern {

  public static void main(String[] args) {
    EntitySchema original =
        new EntitySchema("schema-1", new ArrayList<>(Arrays.asList("name", "email")));
    EntitySchema copy = CloningService.getInstance().clone(original);
    copy.getAttributes().add("phone");
    System.out.println("original attrs: " + original.getAttributes());
    System.out.println("copy attrs: " + copy.getAttributes());
    System.out.println("different instances: " + (original != copy));
  }
}
