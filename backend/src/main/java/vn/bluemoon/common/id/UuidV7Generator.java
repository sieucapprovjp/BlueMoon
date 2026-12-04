package vn.bluemoon.common.id;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.id.IdentifierGenerator;

/** Hibernate identifier generator that produces RFC 9562 version 7 identifiers. */
public class UuidV7Generator implements IdentifierGenerator {

  @Override
  public Object generate(SharedSessionContractImplementor session, Object object) {
    return UuidV7.generate();
  }
}
