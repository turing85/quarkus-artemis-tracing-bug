package de.turing85.quarkus.workshop;

import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.MessageConsumer;
import jakarta.jms.MessageProducer;
import jakarta.jms.Session;

import io.quarkus.logging.Log;
import io.quarkus.runtime.Startup;
import io.quarkus.vertx.ConsumeEvent;
import lombok.AccessLevel;
import lombok.Getter;
import org.apache.activemq.artemis.jms.client.ActiveMQTopic;

@Singleton
@Getter(AccessLevel.PRIVATE)
@SuppressWarnings("unused")
@Startup
public class ArtemisEventListener {
  private static final ActiveMQTopic TOPIC_USER = new ActiveMQTopic("user");

  private final Connection connection;
  private final Session session;
  private final MessageConsumer consumer;

  public ArtemisEventListener(
      @SuppressWarnings("CdiInjectionPointsInspection") ConnectionFactory connectionFactory)
      throws JMSException {
    Log.info("constructor called");
    connection = connectionFactory.createConnection();
    connection.start();
    session = connection.createSession(Session.AUTO_ACKNOWLEDGE);
    consumer = session.createSharedDurableConsumer(TOPIC_USER, "quarkus-workshop-reader");
    consumer.setMessageListener(message -> {
      try {
        Log.infof("User message received: %s", message.getBody(String.class));
      } catch (JMSException e) {
        Log.error("Error during message reception", e);
      }
    });
  }

  @PreDestroy
  void destroy() {
    Log.infof("Destroying listener");
    try {
      consumer.close();
      session.close();
      connection.close();
    } catch (JMSException e) {
      Log.error("Error during shutdown", e);
    }
  }

  @ConsumeEvent(value = "user", blocking = true)
  public void sendUserEvent(String event) {
    try (final Session producerSession = getConnection().createSession(Session.AUTO_ACKNOWLEDGE);
        final MessageProducer producer = producerSession.createProducer(TOPIC_USER)) {
      Log.infof("Sending user event: %s", event);
      producer.send(producerSession.createTextMessage(event));
    } catch (Exception e) {
      Log.error("Error occurred", e);
    }
  }
}
