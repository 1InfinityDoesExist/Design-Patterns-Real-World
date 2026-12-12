package com.realusecase.patterns;

import com.realusecase.patterns.command.DataOperationModel;
import com.realusecase.patterns.command.DeleteDataCommand;
import com.realusecase.patterns.command.IDataOperationCommand;
import com.realusecase.patterns.command.UpdateDataCommand;
import java.util.ArrayList;
import java.util.List;

public class CommandDesignPattern {

  public static void main(String[] args) {
    DataOperationModel model = new DataOperationModel("schema-1");

    List<IDataOperationCommand> queue = new ArrayList<>();
    queue.add(
        new UpdateDataCommand(
            m -> System.out.println("updating references for " + m.getSchemaId()), model));
    queue.add(
        new DeleteDataCommand(
            m -> System.out.println("deleting references for " + m.getSchemaId()), model));

    System.out.println("queued " + queue.size() + " commands");
    for (IDataOperationCommand command : queue) {
      command.execute();
    }
  }
}
