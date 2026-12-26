package com.example.bench.realworld.sb4;

import com.example.bench.realworld.pricing.PricingServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Shared gRPC channel to the pricing backend, mirroring Tenon's GrpcTransport channel reuse.
 *
 * @author Tang
 */
@Configuration
public class GrpcConfig {

    /**
     * Creates the single gRPC channel used by the benchmark service.
     * @param target the pricing backend address
     * @return the managed channel
     */
    @Bean(destroyMethod = "shutdownNow")
    public ManagedChannel pricingChannel(@Value("${bench.pricing-target:127.0.0.1:19090}") String target) {
        return ManagedChannelBuilder.forTarget(target).usePlaintext().build();
    }

    /**
     * Creates the blocking stub bound to the shared channel.
     * @param channel the managed channel
     * @return the generated stub
     */
    @Bean
    public PricingServiceGrpc.PricingServiceBlockingStub pricingStub(ManagedChannel channel) {
        return PricingServiceGrpc.newBlockingStub(channel);
    }
}
