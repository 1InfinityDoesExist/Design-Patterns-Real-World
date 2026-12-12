package com.realusecase.patterns;

import com.realusecase.patterns.chain.ExecuteStage;
import com.realusecase.patterns.chain.ISubstrateStage;
import com.realusecase.patterns.chain.PlanStage;
import com.realusecase.patterns.chain.ProvisionStage;
import com.realusecase.patterns.chain.SubstrateStageContext;

public class ChainOfResponsibilityDesignPattern {

  public static void main(String[] args) {
    ISubstrateStage plan = new PlanStage();
    ISubstrateStage execute = new ExecuteStage();
    ISubstrateStage provision = new ProvisionStage();
    plan.setNext(execute);
    execute.setNext(provision);

    SubstrateStageContext full = new SubstrateStageContext("apply", false);
    plan.handle(full);
    System.out.println("apply: " + full);

    SubstrateStageContext planOnly = new SubstrateStageContext("plan_only", false);
    plan.handle(planOnly);
    System.out.println("plan_only: " + planOnly);

    SubstrateStageContext failClosed = new SubstrateStageContext("apply_fail", false);
    try {
      plan.handle(failClosed);
      System.out.println("apply_fail: " + failClosed);
    } catch (IllegalStateException e) {
      System.out.println("apply_fail: aborted - " + e.getMessage());
    }
  }
}
