package com.realusecase.patterns.chain;

public class PlanStage implements ISubstrateStage {

  private ISubstrateStage next;

  @Override
  public void setNext(ISubstrateStage next) {
    this.next = next;
  }

  @Override
  public void handle(SubstrateStageContext context) {
    context.setPlan("planned");
    if ("plan_only".equalsIgnoreCase(context.getMode())) {
      System.out.println("plan_only mode, stopping chain after plan");
      return;
    }
    if (next != null) {
      next.handle(context);
    }
  }
}
