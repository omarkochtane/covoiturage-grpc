package tn.iset.covoiturage.server;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import java.sql.*;
import tn.iset.covoiturage.grpc.*;

/** NotationService : appelle ReservationService puis TrajetService pour retrouver le conducteur a noter. */
public class NotationServiceImpl extends NotationServiceGrpc.NotationServiceImplBase {

    private final ReservationServiceGrpc.ReservationServiceBlockingStub reservationClient;
    private final TrajetServiceGrpc.TrajetServiceBlockingStub trajetClient;

    public NotationServiceImpl(ReservationServiceGrpc.ReservationServiceBlockingStub reservationClient,
                               TrajetServiceGrpc.TrajetServiceBlockingStub trajetClient) {
        this.reservationClient = reservationClient;
        this.trajetClient = trajetClient;
    }

    @Override
    public void noter(NoterRequest r, StreamObserver<Note> out) {
        if (r.getNote() < 1 || r.getNote() > 10) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("La note doit etre entre 1 et 10").asRuntimeException());
            return;
        }
        String conducteur;
        try {
            // pas de reservation => pas de note (NOT_FOUND propage)
            Reservation res = reservationClient.obtenir(ReservationId.newBuilder().setId(r.getReservationId()).build());
            Trajet t = trajetClient.obtenir(TrajetId.newBuilder().setId(res.getTrajetId()).build());
            conducteur = t.getConducteur();
        } catch (StatusRuntimeException e) {
            out.onError(e.getStatus().asRuntimeException());
            return;
        }
        try (Connection c = Db.get();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO note(reservation_id,conducteur,note,commentaire) VALUES(?,?,?,?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, r.getReservationId());
            ps.setString(2, conducteur);
            ps.setInt(3, r.getNote());
            ps.setString(4, r.getCommentaire());
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                k.next();
                out.onNext(Note.newBuilder().setId(k.getInt(1)).setReservationId(r.getReservationId())
                        .setConducteur(conducteur).setNote(r.getNote()).setCommentaire(r.getCommentaire()).build());
                out.onCompleted();
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            out.onError(Status.ALREADY_EXISTS.withDescription("Cette reservation a deja ete notee").asRuntimeException());
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void listerMoyennes(Vide r, StreamObserver<Moyenne> out) {
        try (Connection c = Db.get();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT conducteur, AVG(note) AS m, COUNT(*) AS n FROM note GROUP BY conducteur ORDER BY m DESC, n DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.onNext(Moyenne.newBuilder().setConducteur(rs.getString("conducteur"))
                        .setMoyenne(rs.getDouble("m")).setNombre(rs.getInt("n")).build());
            }
            out.onCompleted();
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void moyenneConducteur(MoyenneRequest r, StreamObserver<Moyenne> out) {
        try (Connection c = Db.get();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COALESCE(AVG(note),0) AS m, COUNT(*) AS n FROM note WHERE conducteur=?")) {
            ps.setString(1, r.getConducteur().trim());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt("n") == 0) {
                    out.onError(Status.NOT_FOUND.withDescription("Aucune note pour " + r.getConducteur()).asRuntimeException());
                    return;
                }
                out.onNext(Moyenne.newBuilder().setConducteur(r.getConducteur().trim())
                        .setMoyenne(rs.getDouble("m")).setNombre(rs.getInt("n")).build());
                out.onCompleted();
            }
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }
}
