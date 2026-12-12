package com.realusecase.patterns.adapter.adaptee;

import java.util.List;

public interface IDbSubstrateAdaptee {

  String substrate();

  List<EngineStatement> nativeStatements(String name);
}
