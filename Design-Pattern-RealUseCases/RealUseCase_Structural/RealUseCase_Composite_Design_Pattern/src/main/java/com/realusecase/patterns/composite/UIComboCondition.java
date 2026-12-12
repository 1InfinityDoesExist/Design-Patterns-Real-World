package com.realusecase.patterns.composite;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class UIComboCondition extends AbstractUICondition {

  private final Op comboOp;
  private final List<AbstractUICondition> conditions;

  public UIComboCondition(Op comboOp, AbstractUICondition... conditions) {
    this.comboOp = comboOp;
    this.conditions = new ArrayList<>(Arrays.asList(conditions));
  }

  @Override
  public String toSql() {
    return "("
        + conditions.stream()
            .map(AbstractUICondition::toSql)
            .collect(Collectors.joining(" " + comboOp.name() + " "))
        + ")";
  }
}
