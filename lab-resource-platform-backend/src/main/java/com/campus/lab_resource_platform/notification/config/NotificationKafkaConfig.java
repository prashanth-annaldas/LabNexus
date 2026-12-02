
package com.campus.lab_resource_platform.notification.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class NotificationKafkaConfig {

    @Bean
    public NewTopic notificationTopic() {
        return TopicBuilder.name("lab.notifications")
                .partitions(3)
                .replicas(1)
                .build();
    }
}
