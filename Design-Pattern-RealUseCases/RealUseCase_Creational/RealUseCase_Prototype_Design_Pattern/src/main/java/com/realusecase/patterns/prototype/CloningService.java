package com.realusecase.patterns.prototype;

public class CloningService {

  private CloningService() {}

  private static final class InstanceHolder {
    private static final CloningService INSTANCE = new CloningService();
  }

  public static CloningService getInstance() {
    return InstanceHolder.INSTANCE;
  }

  public EntitySchema clone(EntitySchema source) {
    return source.cloneSchema();
  }
}
