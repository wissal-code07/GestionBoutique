package boutique.modele;

/**
 * Une commande : un client achète une quantité d'un seul produit.
 * Responsable : Membre 1.
 */
public class Commande {

    /** État d'une commande. EN_ATTENTE -> CONFIRMEE -> LIVREE ; annulable avant la livraison. */
    public enum Statut {
        EN_ATTENTE("En attente"), CONFIRMEE("Confirmée"), LIVREE("Livrée"), ANNULEE("Annulée");

        private final String libelle;

        Statut(String libelle) {
            this.libelle = libelle;
        }

        public String getLibelle() {
            return libelle;
        }

        public boolean peutDevenir(Statut suivant) {
            return switch (this) {
                case EN_ATTENTE -> suivant == CONFIRMEE || suivant == ANNULEE;
                case CONFIRMEE -> suivant == LIVREE || suivant == ANNULEE;
                case LIVREE, ANNULEE -> false;
            };
        }
    }

    private final int id;
    private final String client;
    private final int idProduit;
    private final int quantite;
    private volatile Statut statut;

    public Commande(int id, String client, int idProduit, int quantite) {
        this(id, client, idProduit, quantite, Statut.EN_ATTENTE);
    }

    public Commande(int id, String client, int idProduit, int quantite, Statut statut) {
        this.statut = statut;
        this.id = id;
        this.client = client;
        this.idProduit = idProduit;
        this.quantite = quantite;
    }

    public int getId() {
        return id;
    }

    public String getClient() {
        return client;
    }

    public int getIdProduit() {
        return idProduit;
    }

    public int getQuantite() {
        return quantite;
    }

    public Statut getStatut() {
        return statut;
    }

    /** Réservé à GestionStock, qui vérifie que le changement est permis. */
    void setStatut(Statut statut) {
        this.statut = statut;
    }
}
