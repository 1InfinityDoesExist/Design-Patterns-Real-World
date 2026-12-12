package com.realusecase.patterns.command;

public class DeleteDataCommand implements IDataOperationCommand {

  private final IPerformDeleteOperationsService deleteService;
  private final DataOperationModel dataOperationModel;

  public DeleteDataCommand(
      IPerformDeleteOperationsService deleteService, DataOperationModel dataOperationModel) {
    this.deleteService = deleteService;
    this.dataOperationModel = dataOperationModel;
  }

  @Override
  public void execute() {
    deleteService.performDeleteOperations(dataOperationModel);
  }
}
