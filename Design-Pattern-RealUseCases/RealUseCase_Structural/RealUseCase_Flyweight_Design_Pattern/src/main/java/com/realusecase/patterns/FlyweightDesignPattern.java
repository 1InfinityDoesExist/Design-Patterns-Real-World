package com.realusecase.patterns;

import com.realusecase.patterns.flyweight.ObjectMapperFlyweightFactory;
import com.realusecase.patterns.flyweight.SharedObjectMapper;

public class FlyweightDesignPattern {

  public static void main(String[] args) {
    SharedObjectMapper defaultMapperFirstRequest =
        ObjectMapperFlyweightFactory.forConfig("default");
    SharedObjectMapper defaultMapperSecondRequest =
        ObjectMapperFlyweightFactory.forConfig("default");
    SharedObjectMapper strictMapper = ObjectMapperFlyweightFactory.forConfig("strict");

    System.out.println(
        "default shared: " + (defaultMapperFirstRequest == defaultMapperSecondRequest));
    System.out.println(
        "different config new instance: " + (defaultMapperFirstRequest != strictMapper));

    System.out.println(defaultMapperFirstRequest.serialize(101));
    System.out.println(defaultMapperSecondRequest.serialize("second-payload"));
    System.out.println(strictMapper.serialize(101));
  }
}
