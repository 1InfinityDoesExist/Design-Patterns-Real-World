package com.realusecase.patterns.abstractfactory;

import java.util.EnumMap;
import java.util.Map;

public class DataOperationServiceFactory {

  private final Map<DBType, IPerformDeleteOperationsService> deleteServices =
      new EnumMap<>(DBType.class);
  private final Map<DBType, IPerformUpdateOperationsService> updateServices =
      new EnumMap<>(DBType.class);

  public void register(
      DBType dbType,
      IPerformDeleteOperationsService deleteService,
      IPerformUpdateOperationsService updateService) {
    deleteServices.put(dbType, deleteService);
    updateServices.put(dbType, updateService);
  }

  public IDataOperationServices forDb(final DBType dbType) {
    return new IDataOperationServices() {
      @Override
      public IPerformDeleteOperationsService delete() {
        return deleteServices.get(dbType);
      }

      @Override
      public IPerformUpdateOperationsService update() {
        return updateServices.get(dbType);
      }
    };
  }
}
