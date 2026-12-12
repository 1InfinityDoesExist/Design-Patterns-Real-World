package com.realusecase.patterns.factory;

public interface ICrudService {

  DBType dbType();

  String read(String id);
}
