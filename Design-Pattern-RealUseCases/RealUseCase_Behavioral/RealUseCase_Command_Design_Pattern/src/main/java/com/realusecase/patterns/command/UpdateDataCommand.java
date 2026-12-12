package com.realusecase.patterns.command;

public class UpdateDataCommand implements IDataOperationCommand {

  private final IPerformUpdateOperationsService updateService;
  private final DataOperationModel dataOperationModel;

  public UpdateDataCommand(
      IPerformUpdateOperationsService updateService, DataOperationModel dataOperationModel) {
    this.updateService = updateService;
    this.dataOperationModel = dataOperationModel;
  }

  @Override
  public void execute() {
    updateService.performUpdateOperations(dataOperationModel);
  }
}
