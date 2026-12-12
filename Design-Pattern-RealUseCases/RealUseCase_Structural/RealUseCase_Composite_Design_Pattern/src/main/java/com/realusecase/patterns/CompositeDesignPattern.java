package com.realusecase.patterns;

import com.realusecase.patterns.composite.AbstractUICondition;
import com.realusecase.patterns.composite.Op;
import com.realusecase.patterns.composite.UIComboCondition;
import com.realusecase.patterns.composite.UICondition;

public class CompositeDesignPattern {

  public static void main(String[] args) {
    AbstractUICondition tree =
        new UIComboCondition(
            Op.AND,
            new UICondition("age", ">", "18"),
            new UIComboCondition(
                Op.OR,
                new UICondition("country", "=", "IN"),
                new UICondition("country", "=", "US")));
    System.out.println(tree.toSql());
  }
}
