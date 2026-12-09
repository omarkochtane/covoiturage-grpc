package tn.iset.covoiturage.server;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import java.sql.*;
import tn.iset.covoiturage.grpc.*;

/** ReservationService : appelle TrajetService (via gRPC) pour verifier le trajet et reduire les places. */
public class ReservationServiceImpl extends ReservationServiceGrpc.ReservationServiceImplBase {

    private final TrajetServiceGrpc.TrajetServiceBlockingStub trajetClient;

    public ReservationServiceImpl(TrajetServiceGrpc.TrajetServiceBlockingStub trajetClient) {
        this.trajetClient = trajetClient;
    }

    static Reservation map(ResultSet rs) throws SQLException {
        return Reservation.newBuilder()
                .setId(rs.getInt("id"))
                .setTrajetId(rs.getInt("trajet_id"))
                .setPassager(rs.getString("passager"))
                .setStatut(rs.getString("statut"))
                .build();
    }

    @Override
    public void reserver(ReserverRequest r, StreamObserver<Reservation> out) {
        if (r.getPassager().trim().isEmpty()) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("Le nom du passager est obligatoire").asRuntimeException());
            return;
        }
        try {
            // 1) appel gRPC -> TrajetService.Obtenir (NOT_FOUND si inexistant)
            Trajet t = trajetClient.obtenir(TrajetId.newBuilder().setId(r.getTrajetId()).build());
            if (t.getConducteur().equalsIgnoreCase(r.getPassager().trim())) {
                out.onError(Status.FAILED_PRECONDITION.withDescription("Le conducteur ne peut pas reserver son propre trajet").asRuntimeException());
                return;
            }
            // 2) appel gRPC -> TrajetService.DecrementerPlaces (FAILED_PRECONDITION si complet)
            trajetClient.decrementerPlaces(TrajetId.newBuilder().setId(r.getTrajetId()).build());
        } catch (StatusRuntimeException e) {
            out.onError(e.getStatus().asRuntimeException());   // on propage l'erreur du service appele
            return;
        }
        // 3) on enregistre la reservation
        try (Connection c = Db.get();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO reservation(trajet_id,passager,statut) VALUES(?,?,'CONFIRMEE')",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, r.getTrajetId());
            ps.setString(2, r.getPassager().trim());
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                k.next();
                out.onNext(Reservation.newBuilder().setId(k.getInt(1)).setTrajetId(r.getTrajetId())
                        .setPassager(r.getPassager().trim()).setStatut("CONFIRMEE").build());
                out.onCompleted();
            }
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void obtenir(ReservationId r, StreamObserver<Reservation> out) {
        try (Connection c = Db.get();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM reservation WHERE id=?")) {
            ps.setInt(1, r.getId());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    out.onError(Status.NOT_FOUND.withDescription("Reservation " + r.getId() + " introuvable").asRuntimeException());
                    return;
                }
                out.onNext(map(rs));
                out.onCompleted();
            }
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void listerParTrajet(TrajetId r, StreamObserver<Reservation> out) {
        try (Connection c = Db.get();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM reservation WHERE trajet_id=? ORDER BY id")) {
            ps.setInt(1, r.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.onNext(map(rs));
                }
            }
            out.onCompleted();
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }
}
