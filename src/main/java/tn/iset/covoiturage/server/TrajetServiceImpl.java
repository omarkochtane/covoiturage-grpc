package tn.iset.covoiturage.server;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.sql.*;
import tn.iset.covoiturage.grpc.*;

public class TrajetServiceImpl extends TrajetServiceGrpc.TrajetServiceImplBase {

    static Trajet map(ResultSet rs) throws SQLException {
        return Trajet.newBuilder()
                .setId(rs.getInt("id"))
                .setConducteur(rs.getString("conducteur"))
                .setDepart(rs.getString("depart"))
                .setDestination(rs.getString("destination"))
                .setDateHeure(rs.getString("date_heure"))
                .setPlacesTotal(rs.getInt("places_total"))
                .setPlacesDispo(rs.getInt("places_dispo"))
                .setPrix(rs.getDouble("prix"))
                .build();
    }

    private static Trajet findById(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM trajet WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    @Override
    public void publier(PublierTrajetRequest r, StreamObserver<Trajet> out) {
        if (r.getConducteur().trim().isEmpty() || r.getDepart().trim().isEmpty()
                || r.getDestination().trim().isEmpty()) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("Conducteur, depart et destination sont obligatoires").asRuntimeException());
            return;
        }
        if (r.getPlaces() <= 0 || r.getPrix() < 0) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("Nombre de places > 0 et prix >= 0 requis").asRuntimeException());
            return;
        }
        try (Connection c = Db.get();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO trajet(conducteur,depart,destination,date_heure,places_total,places_dispo,prix) VALUES(?,?,?,?,?,?,?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, r.getConducteur().trim());
            ps.setString(2, r.getDepart().trim());
            ps.setString(3, r.getDestination().trim());
            ps.setString(4, r.getDateHeure());
            ps.setInt(5, r.getPlaces());
            ps.setInt(6, r.getPlaces());
            ps.setDouble(7, r.getPrix());
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                k.next();
                out.onNext(findById(c, k.getInt(1)));
                out.onCompleted();
            }
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void chercher(ChercherTrajetRequest r, StreamObserver<Trajet> out) {
        String sql = "SELECT * FROM trajet WHERE places_dispo > 0 AND depart LIKE ? AND destination LIKE ? ORDER BY date_heure";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, "%" + r.getDepart().trim() + "%");
            ps.setString(2, "%" + r.getDestination().trim() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.onNext(map(rs));          // on envoie les trajets un par un (streaming)
                }
            }
            out.onCompleted();
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void obtenir(TrajetId r, StreamObserver<Trajet> out) {
        try (Connection c = Db.get()) {
            Trajet t = findById(c, r.getId());
            if (t == null) {
                out.onError(Status.NOT_FOUND.withDescription("Trajet " + r.getId() + " introuvable").asRuntimeException());
                return;
            }
            out.onNext(t);
            out.onCompleted();
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void decrementerPlaces(TrajetId r, StreamObserver<Trajet> out) {
        try (Connection c = Db.get()) {
            // UPDATE atomique : evite de depasser le nombre de places meme avec 2 reservations simultanees
            int n;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE trajet SET places_dispo = places_dispo - 1 WHERE id=? AND places_dispo > 0")) {
                ps.setInt(1, r.getId());
                n = ps.executeUpdate();
            }
            if (n == 0) {
                Trajet t = findById(c, r.getId());
                if (t == null) {
                    out.onError(Status.NOT_FOUND.withDescription("Trajet " + r.getId() + " introuvable").asRuntimeException());
                } else {
                    out.onError(Status.FAILED_PRECONDITION.withDescription("Trajet complet : plus de places disponibles").asRuntimeException());
                }
                return;
            }
            out.onNext(findById(c, r.getId()));
            out.onCompleted();
        } catch (SQLException e) {
            out.onError(Status.INTERNAL.withDescription("Erreur base de donnees: " + e.getMessage()).asRuntimeException());
        }
    }
}
