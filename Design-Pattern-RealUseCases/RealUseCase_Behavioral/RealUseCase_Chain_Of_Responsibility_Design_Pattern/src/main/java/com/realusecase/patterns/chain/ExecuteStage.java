package com.realusecase.patterns.chain;

public class ExecuteStage implements ISubstrateStage {

  private ISubstrateStage next;

  @Override
  public void setNext(ISubstrateStage next) {
    this.next = next;
  }

  @Override
  public void handle(SubstrateStageContext context) {
    boolean failed = "apply_fail".equalsIgnoreCase(context.getMode());
    context.setExecutionFailed(failed);
    context.setExecuted(failed ? "execution_failed" : "executed");
    if (failed && !context.isFailOpen()) {
      throw new IllegalStateException(
          "substrate execution failed and fail-open is disabled, aborting chain");
    }
    if (next != null) {
      next.handle(context);
    }
  }
}
