package com.realusecase.patterns.chain;

public class ProvisionStage implements ISubstrateStage {

  private ISubstrateStage next;

  @Override
  public void setNext(ISubstrateStage next) {
    this.next = next;
  }

  @Override
  public void handle(SubstrateStageContext context) {
    context.setProvisioned("provisioned");
    if (next != null) {
      next.handle(context);
    }
  }
}
