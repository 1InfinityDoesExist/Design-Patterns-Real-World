package com.realusecase.patterns.abstractfactory;

public interface IDataOperationServices {

  IPerformDeleteOperationsService delete();

  IPerformUpdateOperationsService update();
}
