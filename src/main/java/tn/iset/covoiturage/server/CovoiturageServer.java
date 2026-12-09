package tn.iset.covoiturage.server;

import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ManagedChannelBuilder;
import tn.iset.covoiturage.grpc.*;

/** Demarre les 3 services sur le port 50051. Les services s'appellent entre eux via des stubs gRPC. */
public class CovoiturageServer {
    public static void main(String[] args) throws Exception {
        int port = 50051;
        // canal "interne" : le serveur est client de lui-meme (comme 3 microservices sur le meme port)
        ManagedChannel internal = ManagedChannelBuilder.forAddress("localhost", port).usePlaintext().build();
        TrajetServiceGrpc.TrajetServiceBlockingStub trajetStub = TrajetServiceGrpc.newBlockingStub(internal);
        ReservationServiceGrpc.ReservationServiceBlockingStub reservationStub = ReservationServiceGrpc.newBlockingStub(internal);

        Server server = ServerBuilder.forPort(port)
                .addService(new TrajetServiceImpl())
                .addService(new ReservationServiceImpl(trajetStub))
                .addService(new NotationServiceImpl(reservationStub, trajetStub))
                .build()
                .start();
        System.out.println("Serveur Covoiturage gRPC demarre sur le port " + port);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.shutdown();
            internal.shutdown();
        }));
        server.awaitTermination();
    }
}
