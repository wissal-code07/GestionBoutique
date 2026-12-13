package boutique.serveur;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Diffusion en direct : envoie une même ligne à toutes les connexions qui ont demandé ECOUTER.
 * Responsable : Membre 6.
 *
 * Les envois passent par un seul thread dédié :
 * - le thread du client qui a commandé n'attend jamais les autres clients ;
 * - les annonces arrivent partout dans le même ordre.
 * Une connexion fermée est retirée de la liste à la première erreur d'écriture.
 */
public class Diffuseur {

    private final CopyOnWriteArrayList<BufferedWriter> abonnes = new CopyOnWriteArrayList<>();
    private final ExecutorService envoi = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "diffusion");
        t.setDaemon(true);
        return t;
    });

    /** Ajoute une connexion à l'écoute. */
    public void abonner(BufferedWriter sortie) {
        abonnes.addIfAbsent(sortie);
    }

    /** Retire une connexion (client parti). */
    public void desabonner(BufferedWriter sortie) {
        abonnes.remove(sortie);
    }

    public int nombreAbonnes() {
        return abonnes.size();
    }

    /** Envoie la ligne à toutes les connexions à l'écoute, sans bloquer l'appelant. */
    public void diffuser(String ligne) {
        envoi.execute(() -> {
            for (BufferedWriter sortie : abonnes) {
                try {
                    synchronized (sortie) {   // même verrou que les réponses de GestionClient
                        sortie.write(ligne);
                        sortie.write('\n');
                        sortie.flush();
                    }
                } catch (IOException e) {
                    abonnes.remove(sortie);   // connexion fermée : on l'oublie
                }
            }
        });
    }
}
