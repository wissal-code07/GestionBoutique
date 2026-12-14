package boutique.serveur;

import boutique.modele.Commande;
import boutique.modele.GestionStock;
import boutique.modele.Produit;
import boutique.persistance.Persistance;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Un thread par client connecté : lit les lignes envoyées, répond selon le protocole.
 * Responsable : Membre 2.
 *
 * Utiliser try-with-resources et capturer IOException :
 * un client fermé brutalement ne doit jamais arrêter le serveur.
 */
public class GestionClient implements Runnable {

    private final Socket socket;
    private final GestionStock stock;
    private final Persistance persistance;   // null = pas de sauvegarde (tests)
    private final Diffuseur diffuseur;       // null = pas de diffusion en direct (tests)
    private BufferedWriter sortieCourante;   // pour ECOUTER : la connexion reçoit les annonces
    private boolean ecoute = false;
    private String nomClient;   // null tant que CONNECTER n'a pas été reçu

    public GestionClient(Socket socket, GestionStock stock) {
        this(socket, stock, null);
    }

    /** Membre 6 : avec une Persistance, chaque modification réussie est sauvegardée. */
    public GestionClient(Socket socket, GestionStock stock, Persistance persistance) {
        this(socket, stock, persistance, null);
    }

    /** Membre 6 : avec un Diffuseur, chaque modification est annoncée aux fenêtres à l'écoute. */
    public GestionClient(Socket socket, GestionStock stock, Persistance persistance, Diffuseur diffuseur) {
        this.socket = socket;
        this.stock = stock;
        this.persistance = persistance;
        this.diffuseur = diffuseur;
    }

    @Override
    public void run() {
        try (Socket s = socket;
             BufferedReader entree = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter sortie = new BufferedWriter(
                     new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {

            sortieCourante = sortie;
            String ligne;
            while ((ligne = entree.readLine()) != null) {
                List<String> reponse = traiter(ligne);
                // toute la réponse est envoyée d'un coup
                StringBuilder sb = new StringBuilder();
                for (String l : reponse) {
                    sb.append(l).append('\n');
                }
                synchronized (sortie) {   // le Diffuseur écrit aussi sur cette sortie
                    sortie.write(sb.toString());
                    sortie.flush();
                }
            }
        } catch (IOException e) {
            // client fermé brutalement : on termine seulement ce thread
            System.out.println("Client " + (nomClient == null ? "inconnu" : nomClient)
                    + " déconnecté (" + e.getMessage() + ")");
        } finally {
            if (ecoute && diffuseur != null) {
                diffuseur.desabonner(sortieCourante);
            }
        }
        System.out.println("Fin de la session de " + (nomClient == null ? "inconnu" : nomClient));
    }

    /**
     * Traite une ligne du protocole et renvoie les lignes de réponse
     * (une seule ligne, ou plusieurs lignes terminées par FIN pour les listes).
     * Toute requête refusée renvoie une seule ligne ERREUR;message.
     * Vérifier le nombre de champs et que les nombres sont valides.
     */
    List<String> traiter(String ligne) {
        try {
            if (ligne == null || ligne.trim().isEmpty()) {
                return erreur("Requête vide");
            }
            // -1 : garde les champs vides de fin (ex. "COMMANDER;1;") pour les détecter
            String[] champs = ligne.trim().split(";", -1);
            String commande = champs[0].toUpperCase();

            if (commande.equals("CONNECTER")) {
                return connecter(champs);
            }
            if (nomClient == null) {
                return erreur("Client non connecté");
            }

            switch (commande) {
                case "LISTER" -> {
                    verifierChamps(champs, 1);
                    return lister();
                }
                case "COMMANDER" -> {
                    verifierChamps(champs, 3);
                    exigerClient();
                    return commander(champs);
                }
                case "MES_COMMANDES" -> {
                    verifierChamps(champs, 1);
                    exigerClient();
                    return lignesCommandes(stock.commandesDe(nomClient));
                }
                case "AJOUTER" -> {
                    verifierChamps(champs, 4);
                    exigerAdmin();
                    return ajouter(champs);
                }
                case "STOCK" -> {
                    verifierChamps(champs, 3);
                    exigerAdmin();
                    return modifierStock(champs);
                }
                case "STATUT" -> {
                    verifierChamps(champs, 3);
                    exigerAdmin();
                    return changerStatut(champs);
                }
                case "ECOUTER" -> {
                    verifierChamps(champs, 1);
                    return ecouter();
                }
                case "TOUTES_COMMANDES" -> {
                    verifierChamps(champs, 1);
                    exigerAdmin();
                    return lignesCommandes(stock.toutesCommandes());
                }
                default -> {
                    return erreur("Requête inconnue");
                }
            }
        } catch (IllegalArgumentException e) {
            // refus métier de GestionStock ("Stock insuffisant"...) ou valeur invalide
            return erreur(e.getMessage());
        } catch (RuntimeException e) {
            // bug inattendu : on répond ERREUR et le thread continue
            System.err.println("Erreur interne : " + e);
            return erreur("Erreur interne du serveur");
        }
    }

    // ---------- requêtes ----------

    private List<String> connecter(String[] champs) {
        verifierChamps(champs, 2);
        if (nomClient != null) {
            return erreur("Déjà connecté");
        }
        String nom = champs[1].trim();
        if (nom.isEmpty()) {
            return erreur("Valeur invalide");
        }
        nomClient = nom;
        return reponse("OK");
    }

    private List<String> lister() {
        List<String> lignes = new ArrayList<>();
        for (Produit p : stock.lister()) {
            lignes.add("PRODUIT;" + p.getId() + ";" + p.getNom() + ";" + p.getPrix()
                    + ";" + p.getStock());
        }
        lignes.add("FIN");
        return lignes;
    }

    private List<String> commander(String[] champs) {
        int idProduit = entier(champs[1]);
        int quantite = entier(champs[2]);
        int idCommande = stock.commander(nomClient, idProduit, quantite);
        sauvegarder();
        annoncer("EVT;COMMANDE;" + idCommande + ";" + nomClient + ";" + idProduit + ";" + quantite
                + ";" + stockDe(idProduit));
        return reponse("OK;" + idCommande);
    }

    private List<String> ajouter(String[] champs) {
        String nom = champs[1].trim();
        if (nom.isEmpty()) {
            return erreur("Valeur invalide");
        }
        int prix = entier(champs[2]);
        int quantite = entier(champs[3]);
        int idProduit = stock.ajouter(nom, prix, quantite);
        sauvegarder();
        annoncer("EVT;AJOUT;" + idProduit + ";" + nom + ";" + prix + ";" + quantite);
        return reponse("OK;" + idProduit);
    }

    private List<String> modifierStock(String[] champs) {
        int idProduit = entier(champs[1]);
        int nouveauStock = entier(champs[2]);
        stock.modifierStock(idProduit, nouveauStock);
        sauvegarder();
        annoncer("EVT;STOCK;" + idProduit + ";" + nouveauStock);
        return reponse("OK");
    }

    private List<String> changerStatut(String[] champs) {
        int idCommande = entier(champs[1]);
        Commande.Statut statut;
        try {
            statut = Commande.Statut.valueOf(champs[2].trim());
        } catch (IllegalArgumentException e) {
            return erreur("Valeur invalide");
        }
        Commande c = stock.changerStatut(idCommande, statut);
        sauvegarder();
        annoncer("EVT;STATUT;" + idCommande + ";" + c.getClient() + ";" + statut.name()
                + ";" + c.getIdProduit() + ";" + stockDe(c.getIdProduit()));
        return reponse("OK");
    }

    private List<String> lignesCommandes(List<Commande> commandes) {
        List<String> lignes = new ArrayList<>();
        for (Commande c : commandes) {
            lignes.add("COMMANDE;" + c.getId() + ";" + c.getClient() + ";"
                    + c.getIdProduit() + ";" + c.getQuantite() + ";" + c.getStatut().name());
        }
        lignes.add("FIN");
        return lignes;
    }

    /**
     * Membre 6 : cette connexion devient une connexion d'écoute.
     * Elle reçoit ensuite les lignes EVT;... envoyées par le Diffuseur.
     */
    private List<String> ecouter() {
        if (diffuseur == null || sortieCourante == null) {
            return erreur("Diffusion indisponible");
        }
        if (!ecoute) {
            diffuseur.abonner(sortieCourante);
            ecoute = true;
            System.out.println(nomClient + " écoute les mises à jour ("
                    + diffuseur.nombreAbonnes() + " fenêtre(s) à l'écoute)");
        }
        return reponse("OK");
    }

    /** Membre 6 : annonce une modification à toutes les fenêtres à l'écoute. */
    private void annoncer(String ligne) {
        if (diffuseur != null) {
            diffuseur.diffuser(ligne);
        }
    }

    private int stockDe(int idProduit) {
        for (Produit p : stock.lister()) {
            if (p.getId() == idProduit) {
                return p.getStock();
            }
        }
        return 0;
    }

    // ---------- vérifications et utilitaires ----------

    /**
     * Membre 6 : écrit les fichiers après une modification réussie.
     * Un échec d'écriture est signalé côté serveur mais n'annule pas la requête :
     * la modification est déjà faite en mémoire et sera réécrite à la prochaine sauvegarde.
     */
    private void sauvegarder() {
        if (persistance == null) {
            return;
        }
        try {
            persistance.sauvegarder(stock);
        } catch (IOException e) {
            System.err.println("Sauvegarde impossible : " + e.getMessage());
        }
    }

    /** Le nom "admin" donne les droits administrateur (non sécurisé, voulu par le dossier). */
    private boolean estAdmin() {
        return "admin".equals(nomClient);
    }

    /** Les requêtes réservées à l'administrateur. */
    private void exigerAdmin() {
        if (!estAdmin()) {
            throw new IllegalArgumentException("Droits insuffisants");
        }
    }

    /** Les requêtes réservées aux clients (tableau du dossier : COMMANDER, MES_COMMANDES). */
    private void exigerClient() {
        if (estAdmin()) {
            throw new IllegalArgumentException("Droits insuffisants");
        }
    }

    private void verifierChamps(String[] champs, int attendu) {
        if (champs.length != attendu) {
            throw new IllegalArgumentException("Requête mal formée");
        }
    }

    private int entier(String texte) {
        try {
            return Integer.parseInt(texte.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valeur invalide");
        }
    }

    private List<String> reponse(String ligne) {
        List<String> l = new ArrayList<>();
        l.add(ligne);
        return l;
    }

    private List<String> erreur(String message) {
        // le message ne doit jamais casser le format "une ligne par message"
        String propre = (message == null ? "Erreur" : message).replace('\r', ' ').replace('\n', ' ');
        return reponse("ERREUR;" + propre);
    }
}
