package boutique.client;

import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Écoute des mises à jour en direct envoyées par le serveur.
 * Responsable : Membre 6.
 *
 * Ouvre une DEUXIÈME connexion, à côté de ClientReseau :
 * CONNECTER;nom puis ECOUTER, et ensuite le serveur y envoie une ligne EVT;... à chaque
 * commande, ajout de produit ou changement de stock.
 * Une connexion à part évite qu'une annonce arrive au milieu de la réponse à une requête.
 *
 * Les lignes sont lues dans un thread à part, puis transmises à l'interface dans le thread Swing.
 */
public class EcouteurServeur {

    private volatile Socket socket;
    private volatile boolean actif;

    /**
     * Démarre l'écoute en arrière-plan.
     *
     * @param surEvenement appelé dans le thread Swing pour chaque ligne EVT;...
     * @param surEtat      appelé dans le thread Swing : true = à l'écoute, false = écoute perdue
     */
    public void demarrer(String hote, int port, String nom,
                         Consumer<String> surEvenement, Consumer<Boolean> surEtat) {
        arreter();
        actif = true;
        Thread t = new Thread(() -> ecouter(hote, port, nom, surEvenement, surEtat), "ecoute-" + nom);
        t.setDaemon(true);   // ne retient pas le programme à la fermeture
        t.start();
    }

    private void ecouter(String hote, int port, String nom,
                         Consumer<String> surEvenement, Consumer<Boolean> surEtat) {
        try (Socket s = new Socket(hote, port);
             BufferedReader entree = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter sortie = new BufferedWriter(
                     new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
            socket = s;
            sortie.write("CONNECTER;" + nom + "\nECOUTER\n");
            sortie.flush();

            String ligne;
            while (actif && (ligne = entree.readLine()) != null) {
                final String recu = ligne;
                if (recu.equals("OK")) {
                    SwingUtilities.invokeLater(() -> surEtat.accept(true));
                } else if (recu.startsWith("EVT;")) {
                    SwingUtilities.invokeLater(() -> surEvenement.accept(recu));
                } else if (recu.startsWith("ERREUR;")) {
                    System.err.println("Écoute refusée : " + recu);
                    break;
                }
            }
        } catch (IOException e) {
            // serveur arrêté ou connexion coupée : on le signale ci-dessous
        }
        if (actif) {
            SwingUtilities.invokeLater(() -> surEtat.accept(false));
        }
    }

    /** Arrête l'écoute et ferme la connexion. */
    public void arreter() {
        actif = false;
        Socket s = socket;
        socket = null;
        if (s != null) {
            try {
                s.close();
            } catch (IOException e) {
                // déjà fermée
            }
        }
    }
}
