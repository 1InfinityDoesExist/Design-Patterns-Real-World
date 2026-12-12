package com.realusecase.patterns.abstractfactory.concrete;

import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.IPerformUpdateOperationsService;

public class ElasticUpdateOperationService implements IPerformUpdateOperationsService {

  @Override
  public void performUpdateOperations(DataOperationModel dataOperationModel) {
    System.out.println("elastic: updating references of " + dataOperationModel.getEntityId());
  }
}
