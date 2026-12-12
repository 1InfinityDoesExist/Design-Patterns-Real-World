package com.realusecase.patterns.chain;

public interface ISubstrateStage {

  void handle(SubstrateStageContext context);

  void setNext(ISubstrateStage next);
}
