package com.realusecase.patterns.chain;

public class SubstrateStageContext {

  private final String mode;
  private final boolean failOpen;
  private String plan;
  private String executed;
  private String provisioned;
  private boolean executionFailed;

  public SubstrateStageContext(String mode, boolean failOpen) {
    this.mode = mode;
    this.failOpen = failOpen;
  }

  public String getMode() {
    return mode;
  }

  public boolean isFailOpen() {
    return failOpen;
  }

  public void setPlan(String plan) {
    this.plan = plan;
  }

  public void setExecuted(String executed) {
    this.executed = executed;
  }

  public void setProvisioned(String provisioned) {
    this.provisioned = provisioned;
  }

  public boolean isExecutionFailed() {
    return executionFailed;
  }

  public void setExecutionFailed(boolean executionFailed) {
    this.executionFailed = executionFailed;
  }

  @Override
  public String toString() {
    return "plan="
        + plan
        + ", executed="
        + executed
        + ", provisioned="
        + provisioned
        + ", executionFailed="
        + executionFailed;
  }
}
