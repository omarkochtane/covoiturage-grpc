package tn.iset.covoiturage.client;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import java.util.Iterator;
import tn.iset.covoiturage.grpc.*;

/** Scenario de test complet (lancer le serveur avant). */
public class ClientConsole {
    public static void main(String[] args) {
        ManagedChannel ch = ManagedChannelBuilder.forAddress("localhost", 50051).usePlaintext().build();
        TrajetServiceGrpc.TrajetServiceBlockingStub trajets = TrajetServiceGrpc.newBlockingStub(ch);
        ReservationServiceGrpc.ReservationServiceBlockingStub reservations = ReservationServiceGrpc.newBlockingStub(ch);
        NotationServiceGrpc.NotationServiceBlockingStub notations = NotationServiceGrpc.newBlockingStub(ch);

        try {
            System.out.println("== 1. Publier un trajet (1 place seulement)");
            Trajet t = trajets.publier(PublierTrajetRequest.newBuilder().setConducteur("Ahmed")
                    .setDepart("Kelibia").setDestination("Tunis").setDateHeure("2026-12-01 08:00")
                    .setPlaces(1).setPrix(12.5).build());
            System.out.println("Trajet cree : id=" + t.getId() + " places=" + t.getPlacesDispo());

            System.out.println("== 2. Chercher (server streaming)");
            Iterator<Trajet> it = trajets.chercher(ChercherTrajetRequest.newBuilder().setDepart("Kelibia").build());
            while (it.hasNext()) {
                Trajet x = it.next();
                System.out.println(" - #" + x.getId() + " " + x.getDepart() + " -> " + x.getDestination()
                        + " (" + x.getConducteur() + ", " + x.getPlacesDispo() + " places, " + x.getPrix() + " DT)");
            }

            System.out.println("== 3. Reserver");
            Reservation r = reservations.reserver(ReserverRequest.newBuilder().setTrajetId(t.getId()).setPassager("Omar").build());
            System.out.println("Reservation id=" + r.getId() + " statut=" + r.getStatut());

            System.out.println("== 4. Erreur attendue : trajet complet");
            try {
                reservations.reserver(ReserverRequest.newBuilder().setTrajetId(t.getId()).setPassager("Sarra").build());
            } catch (StatusRuntimeException e) {
                System.out.println("OK -> " + e.getStatus().getCode() + " : " + e.getStatus().getDescription());
            }

            System.out.println("== 5. Erreur attendue : trajet inexistant");
            try {
                reservations.reserver(ReserverRequest.newBuilder().setTrajetId(99999).setPassager("Omar").build());
            } catch (StatusRuntimeException e) {
                System.out.println("OK -> " + e.getStatus().getCode() + " : " + e.getStatus().getDescription());
            }

            System.out.println("== 6. Noter le conducteur");
            Note n = notations.noter(NoterRequest.newBuilder().setReservationId(r.getId()).setNote(9).setCommentaire("Tres ponctuel").build());
            System.out.println("Note enregistree pour " + n.getConducteur() + " : " + n.getNote() + "/10");

            System.out.println("== 7. Erreur attendue : noter sans reservation");
            try {
                notations.noter(NoterRequest.newBuilder().setReservationId(99999).setNote(8).build());
            } catch (StatusRuntimeException e) {
                System.out.println("OK -> " + e.getStatus().getCode() + " : " + e.getStatus().getDescription());
            }

            System.out.println("== 8. Moyenne du conducteur");
            Moyenne m = notations.moyenneConducteur(MoyenneRequest.newBuilder().setConducteur("Ahmed").build());
            System.out.println(m.getConducteur() + " : " + m.getMoyenne() + "/10 sur " + m.getNombre() + " note(s)");
        } catch (StatusRuntimeException e) {
            System.out.println("ERREUR gRPC : " + e.getStatus());
        } finally {
            ch.shutdown();
        }
    }
}
