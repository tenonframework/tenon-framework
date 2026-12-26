package com.example.bench.realworld.backend;

import com.example.bench.realworld.pricing.QuoteRequest;
import com.example.bench.realworld.pricing.QuoteResponse;
import com.example.bench.realworld.pricing.PricingServiceGrpc;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Shared gRPC pricing backend used by both Tenon and Spring Boot 4 benchmark applications.
 *
 * <p>Framework-neutral: the same process and pricing logic serve both stacks so remote-call
 * measurements compare HTTP client orchestration rather than the backend implementation.</p>
 *
 * @author Tang
 */
public final class PricingBackend {

    private PricingBackend() {
    }

    /**
     * Starts the pricing service on the given port.
     * @param args optional port, defaults to 19090
     * @throws Exception on startup failure
     */
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 19090;
        ExecutorService workers = Executors.newFixedThreadPool(16, r -> {
            Thread t = new Thread(r, "pricing-worker");
            t.setDaemon(true);
            return t;
        });
        Server server = ServerBuilder.forPort(port)
                .addService(new PricingServiceImpl())
                .executor(workers)
                .build()
                .start();
        System.out.println("pricing-backend listening on " + port);
        server.awaitTermination();
    }

    private static final class PricingServiceImpl extends PricingServiceGrpc.PricingServiceImplBase {

        @Override
        public void quote(QuoteRequest request, StreamObserver<QuoteResponse> responseObserver) {
            String sku = request.getSku();
            int qty = Math.max(1, request.getQty());
            double base = 10.0 + (Math.abs(sku.hashCode()) % 900);
            double discount = qty >= 20 ? 0.15 : qty >= 10 ? 0.08 : 0.0;
            // Deterministic lightweight pricing rule calculation (~microseconds).
            double factor = 1.0;
            int seed = sku.hashCode() ^ (int) request.getOrderId();
            for (int i = 0; i < 32; i++) {
                seed = seed * 31 + i;
                factor += ((seed & 0xFF) / 255.0) * 0.0001;
            }
            double unitPrice = Math.round(base * factor * 100.0) / 100.0;
            double total = Math.round(unitPrice * qty * (1.0 - discount) * 100.0) / 100.0;
            responseObserver.onNext(QuoteResponse.newBuilder()
                    .setSku(sku)
                    .setQty(qty)
                    .setUnitPrice(unitPrice)
                    .setDiscount(discount)
                    .setTotal(total)
                    .setRegion("cn-east")
                    .build());
            responseObserver.onCompleted();
        }
    }
}
