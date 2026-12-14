package boutique.client;

import boutique.modele.Commande;
import boutique.modele.Produit;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


public class ClientReseau {

    private Socket socket;
    private BufferedReader entree;
    private BufferedWriter sortie;

    /** Ouvre la connexion et envoie CONNECTER;nom. */
    public synchronized void connecter(String hote, int port, String nom)
            throws IOException, ErreurServeurException {
        verifierTexte(nom);
        fermer(); // si une ancienne connexion existe
        try {
            socket = new Socket(hote, port);
            entree = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            sortie = new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            envoyer("CONNECTER;" + nom);
            lireOk();
        } catch (IOException | ErreurServeurException e) {
            fermer();
            throw e;
        }
    }

    public synchronized List<Produit> lister() throws IOException, ErreurServeurException {
        envoyer("LISTER");
        List<Produit> produits = new ArrayList<>();
        for (String[] c : lireListe("PRODUIT", 5)) {
            produits.add(new Produit(entier(c[1]), c[2], entier(c[3]), entier(c[4])));
        }
        return produits;
    }

     public synchronized int commander(int idProduit, int quantite)
            throws IOException, ErreurServeurException {
        envoyer("COMMANDER;" + idProduit + ";" + quantite);
        return lireId();
    }

    public synchronized List<Commande> mesCommandes() throws IOException, ErreurServeurException {
        envoyer("MES_COMMANDES");
        return lireCommandes();
    }

    public synchronized int ajouter(String nom, int prix, int stock)
            throws IOException, ErreurServeurException {
        verifierTexte(nom);
        envoyer("AJOUTER;" + nom + ";" + prix + ";" + stock);
        return lireId();
    }

    public synchronized void modifierStock(int idProduit, int nouveauStock)
            throws IOException, ErreurServeurException {
        envoyer("STOCK;" + idProduit + ";" + nouveauStock);
        lireOk();
    }

    public synchronized List<Commande> toutesCommandes() throws IOException, ErreurServeurException {
        envoyer("TOUTES_COMMANDES");
        return lireCommandes();
    }

    public synchronized void changerStatut(int idCommande, Commande.Statut statut)
            throws IOException, ErreurServeurException {
        envoyer("STATUT;" + idCommande + ";" + statut.name());
        lireOk();
    }

    /** Ferme la connexion (sans effet si elle n'est pas ouverte). */
    public synchronized void fermer() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e) {
                // rien à faire : on abandonne la connexion de toute façon
            }
        }
        socket = null;
        entree = null;
        sortie = null;
    }

    // ---------- utilitaires ----------

    /** Un ';' ou un retour à la ligne casserait le protocole. */
    private void verifierTexte(String texte) throws ErreurServeurException {
        if (texte == null || texte.isBlank() || texte.contains(";")
                || texte.contains("\n") || texte.contains("\r")) {
            throw new ErreurServeurException("Valeur invalide");
        }
    }

    private void envoyer(String ligne) throws IOException {
        if (sortie == null) {
            throw new IOException("Non connecté au serveur");
        }
        sortie.write(ligne);
        sortie.write('\n');
        sortie.flush();
    }

    private String lireLigne() throws IOException, ErreurServeurException {
        String ligne = entree.readLine();
        if (ligne == null) {
            throw new IOException("Connexion fermée par le serveur");
        }
        if (ligne.startsWith("ERREUR;")) {
            throw new ErreurServeurException(ligne.substring("ERREUR;".length()));
        }
        return ligne;
    }

    private void lireOk() throws IOException, ErreurServeurException {
        String ligne = lireLigne();
        if (!ligne.equals("OK")) {
            throw new IOException("Réponse inattendue : " + ligne);
        }
    }

    private int lireId() throws IOException, ErreurServeurException {
        String ligne = lireLigne();
        if (!ligne.startsWith("OK;")) {
            throw new IOException("Réponse inattendue : " + ligne);
        }
        return entier(ligne.substring(3));
    }

    /** Lit des lignes "type;..." jusqu'à FIN. */
    private List<String[]> lireListe(String type, int nbChamps)
            throws IOException, ErreurServeurException {
        List<String[]> resultat = new ArrayList<>();
        String ligne;
        while (!(ligne = lireLigne()).equals("FIN")) {
            String[] champs = ligne.split(";", -1);
            if (champs.length != nbChamps || !champs[0].equals(type)) {
                throw new IOException("Réponse inattendue : " + ligne);
            }
            resultat.add(champs);
        }
        return resultat;
    }

    private List<Commande> lireCommandes() throws IOException, ErreurServeurException {
        List<Commande> commandes = new ArrayList<>();
        for (String[] c : lireListe("COMMANDE", 6)) {
            try {
                commandes.add(new Commande(entier(c[1]), c[2], entier(c[3]), entier(c[4]),
                        Commande.Statut.valueOf(c[5])));
            } catch (IllegalArgumentException e) {
                throw new IOException("État invalide reçu : " + c[5]);
            }
        }
        return commandes;
    }

    private int entier(String texte) throws IOException {
        try {
            return Integer.parseInt(texte);
        } catch (NumberFormatException e) {
            throw new IOException("Nombre invalide reçu : " + texte);
        }
    }
}
