package com.realusecase.patterns;

import com.realusecase.patterns.factory.AbstractCrudServiceCreator;
import com.realusecase.patterns.factory.creators.MongoCrudServiceCreator;
import com.realusecase.patterns.factory.creators.Neo4jCrudServiceCreator;
import com.realusecase.patterns.factory.creators.PostgresCrudServiceCreator;
import java.util.List;

public class FactoryDesignPattern {

  public static void main(String[] args) {
    List<AbstractCrudServiceCreator> creators =
        List.of(
            new MongoCrudServiceCreator(),
            new PostgresCrudServiceCreator(),
            new Neo4jCrudServiceCreator());

    creators.forEach(creator -> System.out.println(creator.fetch("42")));
  }
}
