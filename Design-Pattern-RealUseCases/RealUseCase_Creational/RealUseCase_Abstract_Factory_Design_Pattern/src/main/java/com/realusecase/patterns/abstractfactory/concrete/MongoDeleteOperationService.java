package com.realusecase.patterns.abstractfactory.concrete;

import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.IPerformDeleteOperationsService;

public class MongoDeleteOperationService implements IPerformDeleteOperationsService {

  @Override
  public void performDeleteOperations(DataOperationModel dataOperationModel) {
    System.out.println("mongo: deleting references of " + dataOperationModel.getEntityId());
  }
}
