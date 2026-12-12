package com.realusecase.patterns;

import com.realusecase.patterns.singleton.ObjectMapperSingleton;

public class SingletonDesignPattern {

  public static void main(String[] args) {
    ObjectMapperSingleton first = ObjectMapperSingleton.getInstance();
    ObjectMapperSingleton second = ObjectMapperSingleton.getInstance();
    System.out.println("same instance: " + (first == second));
    System.out.println(first.serialize("realusecase"));
  }
}
