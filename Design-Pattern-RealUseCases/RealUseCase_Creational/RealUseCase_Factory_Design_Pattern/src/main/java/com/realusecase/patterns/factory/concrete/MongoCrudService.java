package com.realusecase.patterns.factory.concrete;

import com.realusecase.patterns.factory.DBType;
import com.realusecase.patterns.factory.ICrudService;

public class MongoCrudService implements ICrudService {

  @Override
  public DBType dbType() {
    return DBType.MONGO;
  }

  @Override
  public String read(String id) {
    return "mongo document " + id;
  }
}
