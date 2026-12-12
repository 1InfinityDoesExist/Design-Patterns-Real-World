package com.realusecase.patterns;

import com.realusecase.patterns.abstractfactory.DBType;
import com.realusecase.patterns.abstractfactory.DataOperationModel;
import com.realusecase.patterns.abstractfactory.DataOperationServiceFactory;
import com.realusecase.patterns.abstractfactory.IDataOperationServices;
import com.realusecase.patterns.abstractfactory.concrete.ElasticDeleteOperationService;
import com.realusecase.patterns.abstractfactory.concrete.ElasticUpdateOperationService;
import com.realusecase.patterns.abstractfactory.concrete.MongoDeleteOperationService;
import com.realusecase.patterns.abstractfactory.concrete.MongoUpdateOperationService;

public class AbstractFactoryDesignPattern {

  public static void main(String[] args) {
    DataOperationServiceFactory factory = new DataOperationServiceFactory();
    factory.register(
        DBType.MONGO, new MongoDeleteOperationService(), new MongoUpdateOperationService());
    factory.register(
        DBType.ELASTIC, new ElasticDeleteOperationService(), new ElasticUpdateOperationService());

    DataOperationModel model = new DataOperationModel("e1");

    IDataOperationServices mongo = factory.forDb(DBType.MONGO);
    mongo.delete().performDeleteOperations(model);
    mongo.update().performUpdateOperations(model);

    IDataOperationServices elastic = factory.forDb(DBType.ELASTIC);
    elastic.delete().performDeleteOperations(model);
    elastic.update().performUpdateOperations(model);
  }
}
