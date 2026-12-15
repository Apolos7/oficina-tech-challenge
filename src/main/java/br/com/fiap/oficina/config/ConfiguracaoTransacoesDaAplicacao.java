package br.com.fiap.oficina.config;

import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import java.lang.reflect.Method;
import org.springframework.aop.Advisor;
import org.springframework.aop.framework.AopUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.RuleBasedTransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttribute;
import org.springframework.transaction.interceptor.TransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionAttributeSourceAdvisor;
import org.springframework.transaction.interceptor.TransactionInterceptor;

@Configuration(proxyBeanMethods = false)
@EnableAspectJAutoProxy(proxyTargetClass = false)
class ConfiguracaoTransacoesDaAplicacao {
    @Bean
    Advisor transacoesDosCasosDeUso(PlatformTransactionManager transactionManager) {
        TransactionAttributeSource atributos = this::atributoTransacional;
        return new TransactionAttributeSourceAdvisor(new TransactionInterceptor(transactionManager, atributos));
    }

    private TransactionAttribute atributoTransacional(Method metodo, Class<?> classeAlvo) {
        Method metodoAlvo = AopUtils.getMostSpecificMethod(metodo, classeAlvo);
        boolean leitura = AnnotatedElementUtils.hasAnnotation(metodoAlvo, TransacaoDeLeitura.class);
        boolean escrita = AnnotatedElementUtils.hasAnnotation(metodoAlvo, TransacaoDeEscrita.class);
        if (leitura && escrita) {
            throw new IllegalStateException("Use apenas uma política transacional por operação");
        }
        if (!leitura && !escrita) {
            return null;
        }
        RuleBasedTransactionAttribute atributo = new RuleBasedTransactionAttribute();
        atributo.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        atributo.setReadOnly(leitura);
        return atributo;
    }
}
