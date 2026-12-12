package com.realusecase.patterns.factory.concrete;

import com.realusecase.patterns.factory.DBType;
import com.realusecase.patterns.factory.ICrudService;

public class PostgresCrudService implements ICrudService {

  @Override
  public DBType dbType() {
    return DBType.POSTGRES;
  }

  @Override
  public String read(String id) {
    return "postgres row " + id;
  }
}
