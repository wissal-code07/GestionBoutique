package boutique.persistance;

import boutique.modele.Commande;
import boutique.modele.GestionStock;
import boutique.modele.Produit;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Sauvegarde et relecture des produits et des commandes dans des fichiers texte.
 * Responsable : Membre 6.
 *
 * sauvegarder est synchronized et écrit d'abord dans un fichier temporaire,
 * puis remplace l'ancien fichier : une coupure ne laisse jamais un fichier à moitié écrit.
 *
 * Format (UTF-8, une ligne par élément, champs séparés par ';' comme dans le protocole) :
 *   produits.txt  : id;nom;prix;stock
 *   commandes.txt : id;client;idProduit;quantite;statut (statut absent = EN_ATTENTE)
 */
public class Persistance {

    public static final String FICHIER_PRODUITS = "produits.txt";
    public static final String FICHIER_COMMANDES = "commandes.txt";

    private final Path fichierProduits;
    private final Path fichierCommandes;

    /** Fichiers dans le dossier courant (là où le serveur est lancé). */
    public Persistance() {
        this(Paths.get(FICHIER_PRODUITS), Paths.get(FICHIER_COMMANDES));
    }

    /** Fichiers choisis : sert aux tests, pour ne pas écraser les vraies données. */
    public Persistance(Path fichierProduits, Path fichierCommandes) {
        this.fichierProduits = fichierProduits;
        this.fichierCommandes = fichierCommandes;
    }

    // ------------------------------------------------------------------ lecture

    /** Relit les fichiers et remplit le stock. Ne fait rien si les fichiers n'existent pas encore. */
    public void charger(GestionStock stock) throws IOException {
        int nbProduits = 0;
        int nbCommandes = 0;

        for (String[] champs : lireLignes(fichierProduits, 4, 4)) {
            try {
                int id = Integer.parseInt(champs[0]);
                String nom = champs[1];
                int prix = Integer.parseInt(champs[2]);
                int quantite = Integer.parseInt(champs[3]);
                if (id <= 0 || nom.isBlank() || prix <= 0 || quantite < 0) {
                    throw new IllegalArgumentException("valeur hors limites");
                }
                stock.restaurerProduit(new Produit(id, nom, prix, quantite));
                nbProduits++;
            } catch (IllegalArgumentException e) {   // NumberFormatException en fait partie
                signalerLigneInvalide(fichierProduits, champs, e);
            }
        }

        for (String[] champs : lireLignes(fichierCommandes, 4, 5)) {
            try {
                int id = Integer.parseInt(champs[0]);
                String client = champs[1];
                int idProduit = Integer.parseInt(champs[2]);
                int quantite = Integer.parseInt(champs[3]);
                if (id <= 0 || client.isBlank() || idProduit <= 0 || quantite <= 0) {
                    throw new IllegalArgumentException("valeur hors limites");
                }
                Commande.Statut statut = champs.length == 5
                        ? Commande.Statut.valueOf(champs[4]) : Commande.Statut.EN_ATTENTE;
                stock.restaurerCommande(new Commande(id, client, idProduit, quantite, statut));
                nbCommandes++;
            } catch (IllegalArgumentException e) {
                signalerLigneInvalide(fichierCommandes, champs, e);
            }
        }

        if (nbProduits + nbCommandes > 0) {
            System.out.println("Données chargées : " + nbProduits + " produit(s), "
                    + nbCommandes + " commande(s)");
        }
    }

    /**
     * Lit un fichier et découpe chaque ligne non vide en champs.
     * Les lignes qui n'ont pas le bon nombre de champs sont signalées et ignorées.
     * Renvoie une liste vide si le fichier n'existe pas.
     */
    private List<String[]> lireLignes(Path fichier, int minChamps, int maxChamps) throws IOException {
        List<String[]> resultat = new ArrayList<>();
        if (!Files.exists(fichier)) {
            return resultat;
        }
        try (BufferedReader lecteur = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            String ligne;
            int numero = 0;
            while ((ligne = lecteur.readLine()) != null) {
                numero++;
                if (ligne.isBlank()) {
                    continue;
                }
                String[] champs = ligne.split(";", -1);
                if (champs.length < minChamps || champs.length > maxChamps) {
                    System.err.println("Ligne " + numero + " ignorée dans " + fichier
                            + " (" + champs.length + " champs au lieu de " + maxChamps + ") : " + ligne);
                    continue;
                }
                for (int i = 0; i < champs.length; i++) {
                    champs[i] = champs[i].trim();
                }
                resultat.add(champs);
            }
        }
        return resultat;
    }

    private void signalerLigneInvalide(Path fichier, String[] champs, Exception e) {
        System.err.println("Ligne ignorée dans " + fichier + " (" + e.getMessage() + ") : "
                + String.join(";", champs));
    }

    // ---------------------------------------------------------------- écriture

    /** Écrit tous les produits et toutes les commandes. */
    public synchronized void sauvegarder(GestionStock stock) throws IOException {
        List<String> lignesProduits = new ArrayList<>();
        List<Produit> produits = stock.lister();
        produits.sort(Comparator.comparingInt(Produit::getId));
        for (Produit p : produits) {
            lignesProduits.add(p.getId() + ";" + p.getNom() + ";" + p.getPrix() + ";" + p.getStock());
        }

        List<String> lignesCommandes = new ArrayList<>();
        List<Commande> commandes = stock.toutesCommandes();
        commandes.sort(Comparator.comparingInt(Commande::getId));
        for (Commande c : commandes) {
            lignesCommandes.add(c.getId() + ";" + c.getClient() + ";"
                    + c.getIdProduit() + ";" + c.getQuantite() + ";" + c.getStatut().name());
        }

        ecrireSansRisque(fichierProduits, lignesProduits);
        ecrireSansRisque(fichierCommandes, lignesCommandes);
    }

    /** Écrit dans fichier.tmp puis remplace le vrai fichier en une seule opération. */
    private void ecrireSansRisque(Path fichier, List<String> lignes) throws IOException {
        Path dossier = fichier.toAbsolutePath().getParent();
        if (dossier != null) {
            Files.createDirectories(dossier);
        }
        Path temporaire = fichier.resolveSibling(fichier.getFileName() + ".tmp");
        try (BufferedWriter ecrivain = Files.newBufferedWriter(temporaire, StandardCharsets.UTF_8)) {
            for (String ligne : lignes) {
                ecrivain.write(ligne);
                ecrivain.newLine();
            }
        }
        try {
            Files.move(temporaire, fichier,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporaire, fichier, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
