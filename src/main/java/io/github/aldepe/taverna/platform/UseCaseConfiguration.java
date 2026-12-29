package io.github.aldepe.taverna.platform;

import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import org.springframework.context.annotation.Role;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/** Creates the use cases with their helpers, and gives each call its transaction, so that they know nothing about Spring. */
@Configuration(proxyBeanMethods = false)
@ComponentScan(
        basePackages = "io.github.aldepe.taverna",
        useDefaultFilters = false,
        includeFilters = @Filter({UseCase.class, Helper.class}),
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
class UseCaseConfiguration {

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor useCaseTransactions(BeanFactory beans) {
        var transactions = new TransactionInterceptor();
        transactions.setTransactionAttributeSource(new MatchAlwaysTransactionAttributeSource());
        transactions.setBeanFactory(beans);
        return new DefaultPointcutAdvisor(new AnnotationMatchingPointcut(UseCase.class), transactions);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
