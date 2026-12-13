package boutique.client;

import boutique.modele.Commande;
import boutique.modele.Produit;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.FontUIResource;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Interface d'achat du client (Membre 4).
 * Tous les appels réseau passent par un SwingWorker pour ne pas figer l'interface.
 *
 * Utilise ClientReseau (Membre 3) : connecter(hote, port, nom), lister(), commander(id, qte),
 * mesCommandes(), fermer().
 *
 * Même charte graphique que FenetreAdmin : menu latéral sombre, cartes blanches, accent turquoise.
 */
public class FenetreClient extends JFrame {

    private static final long serialVersionUID = 3L;

    static {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // apparence par défaut si celle du système n'est pas disponible
        }
        appliquerPolice();
    }

    private static final String HOTE = "localhost";
    private static final int PORT = 5000;
    private static final int SEUIL_STOCK_FAIBLE = 5;

    // ----- couleurs (identiques à FenetreAdmin) -----
    private static final Color SOMBRE = new Color(0x111827);
    private static final Color SOMBRE_SURVOL = new Color(0x1F2937);
    private static final Color ACCENT = new Color(0x0F9D8A);
    private static final Color ACCENT_SURVOL = new Color(0x0B7D6E);
    private static final Color FOND = new Color(0xF3F4F6);
    private static final Color BORDURE = new Color(0xE2E6EC);
    private static final Color TEXTE = new Color(0x111827);
    private static final Color TEXTE_DOUX = new Color(0x6B7280);
    private static final Color GRIS_CLAIR = new Color(0x9CA3AF);
    private static final Color VERT = new Color(0x16A34A);
    private static final Color ORANGE = new Color(0xD97706);
    private static final Color ROUGE = new Color(0xDC2626);
    private static final Color[] TEINTES = {
            new Color(0x0F9D8A), new Color(0x2563EB), new Color(0x7C3AED),
            new Color(0xDB2777), new Color(0xD97706), new Color(0x0891B2)};

    private static final DecimalFormat FORMAT_PRIX;

    static {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.FRANCE);
        s.setGroupingSeparator(' ');
        FORMAT_PRIX = new DecimalFormat("#,##0", s);
    }

    // ----- état -----
    private final ClientReseau reseau;
    private final String nomClient;
    private final List<Produit> catalogue = new ArrayList<>();
    private final List<JComponent> composantsActifs = new ArrayList<>();

    // ----- composants -----
    private final CardLayout pagesLayout = new CardLayout();
    private final JPanel pages = new JPanel(pagesLayout);
    private final Bouton navCatalogue = boutonMenu("Catalogue", Picto.GRILLE);
    private final Bouton navCommandes = boutonMenu("Mes commandes", Picto.DOCUMENT);
    private final JPanel grille = new JPanel(new GridLayout(0, 3, 16, 16));
    private final JLabel sousTitreCatalogue = new JLabel(" ");
    private final ChampIndice recherche = new ChampIndice("Rechercher un produit…");

    private final DefaultTableModel modeleCommandes = new DefaultTableModel(
            new Object[]{"N°", "Produit", "Prix unitaire", "Quantité", "Total"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableCommandes = new JTable(modeleCommandes);
    private final JLabel valeurNbCommandes = new JLabel("0");
    private final JLabel valeurArticles = new JLabel("0");
    private final JLabel valeurDepense = new JLabel("0 DA");

    private final JLabel message = new JLabel(" ");
    private final JLabel pastille = new JLabel(new Puce(GRIS_CLAIR));
    private Timer minuterieMessage;

    public FenetreClient(ClientReseau reseau, String nomClient) {
        super("Boutique en ligne – " + nomClient);
        this.reseau = reseau;
        this.nomClient = nomClient;

        JPanel contenu = new JPanel(new BorderLayout());
        contenu.add(creerMenu(), BorderLayout.WEST);
        pages.add(creerPageCatalogue(), "catalogue");
        pages.add(creerPageCommandes(), "commandes");
        contenu.add(pages, BorderLayout.CENTER);
        contenu.add(creerBarreMessage(), BorderLayout.SOUTH);
        setContentPane(contenu);

        navCatalogue.addActionListener(e -> afficherCatalogue());
        navCommandes.addActionListener(e -> voirMesCommandes());
        selectionnerMenu(navCatalogue);

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                reseau.fermer();
                dispose();
                System.exit(0);
            }
        });
        setMinimumSize(new Dimension(1000, 640));
        setSize(1180, 740);
        setLocationRelativeTo(null);
    }

    // =====================================================================
    // Construction de l'interface
    // =====================================================================

    private JPanel creerMenu() {
        JPanel menu = new JPanel(new BorderLayout());
        menu.setBackground(SOMBRE);
        menu.setPreferredSize(new Dimension(230, 0));
        menu.setBorder(new EmptyBorder(24, 14, 18, 14));

        JPanel haut = new JPanel();
        haut.setOpaque(false);
        haut.setLayout(new BoxLayout(haut, BoxLayout.Y_AXIS));
        JLabel titre = new JLabel("Boutique");
        titre.setForeground(Color.WHITE);
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 24f));
        titre.setBorder(new EmptyBorder(0, 6, 0, 0));
        JLabel sousTitre = new JLabel("Espace client");
        sousTitre.setForeground(GRIS_CLAIR);
        sousTitre.setBorder(new EmptyBorder(2, 6, 26, 0));
        haut.add(aGauche(titre));
        haut.add(aGauche(sousTitre));
        for (Bouton b : new Bouton[]{navCatalogue, navCommandes}) {
            b.setAlignmentX(LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            haut.add(b);
            haut.add(Box.createVerticalStrut(6));
        }
        menu.add(haut, BorderLayout.NORTH);

        // carte de l'utilisateur en bas du menu
        JPanel bas = new JPanel();
        bas.setOpaque(false);
        bas.setLayout(new BoxLayout(bas, BoxLayout.Y_AXIS));

        JPanel profil = new JPanel(new BorderLayout(10, 0));
        profil.setOpaque(false);
        profil.setBorder(new EmptyBorder(0, 4, 12, 0));
        profil.add(new Avatar(nomClient), BorderLayout.WEST);
        JPanel textes = new JPanel(new GridLayout(2, 1));
        textes.setOpaque(false);
        JLabel nom = new JLabel(nomClient);
        nom.setForeground(Color.WHITE);
        nom.setFont(nom.getFont().deriveFont(Font.BOLD, 14f));
        JLabel enLigne = new JLabel("Connecté", new Puce(new Color(0x4CD08A)), SwingConstants.LEFT);
        enLigne.setForeground(new Color(0x4CD08A));
        enLigne.setFont(enLigne.getFont().deriveFont(12f));
        textes.add(nom);
        textes.add(enLigne);
        profil.add(textes, BorderLayout.CENTER);
        profil.setAlignmentX(LEFT_ALIGNMENT);
        profil.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

        Bouton deconnexion = new Bouton("Se déconnecter", null, SOMBRE_SURVOL,
                new Color(0xF1948A), new Color(0x4B5563));
        deconnexion.setIcon(new Icone(Picto.SORTIE, 16, new Color(0xF1948A)));
        deconnexion.setAlignmentX(LEFT_ALIGNMENT);
        deconnexion.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        deconnexion.setHorizontalAlignment(SwingConstants.LEFT);
        deconnexion.addActionListener(e -> seDeconnecter());

        bas.add(profil);
        bas.add(deconnexion);
        menu.add(bas, BorderLayout.SOUTH);
        return menu;
    }

    private JPanel creerPageCatalogue() {
        JPanel page = new JPanel(new BorderLayout(0, 18));
        page.setBackground(FOND);
        page.setBorder(new EmptyBorder(28, 32, 20, 32));

        JPanel entete = new JPanel(new BorderLayout(16, 0));
        entete.setOpaque(false);
        entete.add(blocTitre("Catalogue", sousTitreCatalogue), BorderLayout.WEST);

        JPanel outils = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
        outils.setOpaque(false);
        outils.add(enveloppeRecherche());
        Bouton actualiser = boutonSecondaire("Actualiser", Picto.ACTUALISER);
        actualiser.addActionListener(e -> actualiser());
        composantsActifs.add(actualiser);
        outils.add(actualiser);
        entete.add(outils, BorderLayout.EAST);
        page.add(entete, BorderLayout.NORTH);

        grille.setOpaque(false);
        JPanel haut = new JPanel(new BorderLayout());   // les cartes gardent leur hauteur
        haut.setOpaque(false);
        haut.add(grille, BorderLayout.NORTH);
        JScrollPane defilement = new JScrollPane(haut);
        defilement.setBorder(null);
        defilement.setOpaque(false);
        defilement.getViewport().setBackground(FOND);
        defilement.getVerticalScrollBar().setUnitIncrement(18);
        page.add(defilement, BorderLayout.CENTER);

        recherche.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { remplirGrille(); }
            @Override public void removeUpdate(DocumentEvent e) { remplirGrille(); }
            @Override public void changedUpdate(DocumentEvent e) { remplirGrille(); }
        });
        return page;
    }

    private JPanel creerPageCommandes() {
        JPanel page = new JPanel(new BorderLayout(0, 18));
        page.setBackground(FOND);
        page.setBorder(new EmptyBorder(28, 32, 20, 32));

        JPanel haut = new JPanel(new BorderLayout(0, 18));
        haut.setOpaque(false);
        haut.add(blocTitre("Mes commandes", new JLabel("Historique de vos achats dans la boutique.")),
                BorderLayout.NORTH);
        JPanel stats = new JPanel(new GridLayout(1, 3, 14, 0));
        stats.setOpaque(false);
        stats.add(carteStat("Commandes", valeurNbCommandes, TEINTES[1]));
        stats.add(carteStat("Articles achetés", valeurArticles, TEINTES[2]));
        stats.add(carteStat("Total dépensé", valeurDepense, ACCENT));
        haut.add(stats, BorderLayout.CENTER);
        page.add(haut, BorderLayout.NORTH);

        configurerTable(tableCommandes);
        JScrollPane defilement = new JScrollPane(tableCommandes);
        defilement.setBorder(new BordureArrondie(BORDURE, 12));
        defilement.getViewport().setBackground(Color.WHITE);
        page.add(defilement, BorderLayout.CENTER);
        return page;
    }

    private JPanel creerBarreMessage() {
        JPanel barre = new JPanel(new BorderLayout(8, 0));
        barre.setBackground(Color.WHITE);
        barre.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDURE),
                new EmptyBorder(8, 16, 8, 16)));
        message.setForeground(TEXTE_DOUX);
        barre.add(pastille, BorderLayout.WEST);
        barre.add(message, BorderLayout.CENTER);
        JLabel serveur = new JLabel("Serveur " + HOTE + ":" + PORT);
        serveur.setForeground(GRIS_CLAIR);
        serveur.setFont(serveur.getFont().deriveFont(12f));
        barre.add(serveur, BorderLayout.EAST);
        return barre;
    }

    // ----- carte d'un produit -----

    private JPanel carteProduit(Produit p) {
        Carte carte = new Carte();
        carte.setLayout(new BorderLayout(0, 14));
        carte.setBorder(new EmptyBorder(18, 18, 20, 18));
        carte.setPreferredSize(new Dimension(260, 200));

        JPanel haut = new JPanel(new BorderLayout(12, 0));
        haut.setOpaque(false);
        haut.add(new Vignette(p.getNom(), TEINTES[Math.floorMod(p.getId() - 1, TEINTES.length)]),
                BorderLayout.WEST);
        JPanel noms = new JPanel(new GridLayout(2, 1));
        noms.setOpaque(false);
        JLabel nom = new JLabel(p.getNom());
        nom.setForeground(TEXTE);
        nom.setFont(nom.getFont().deriveFont(Font.BOLD, 15f));
        nom.setToolTipText(p.getNom());
        JLabel ref = new JLabel(String.format("Réf. %03d", p.getId()));
        ref.setForeground(GRIS_CLAIR);
        ref.setFont(ref.getFont().deriveFont(12f));
        noms.add(nom);
        noms.add(ref);
        haut.add(noms, BorderLayout.CENTER);
        carte.add(haut, BorderLayout.NORTH);

        JPanel milieu = new JPanel(new BorderLayout());
        milieu.setOpaque(false);
        JLabel prix = new JLabel(prix(p.getPrix()));
        prix.setForeground(TEXTE);
        prix.setFont(prix.getFont().deriveFont(Font.BOLD, 22f));
        milieu.add(prix, BorderLayout.WEST);
        JPanel badge = new JPanel(new GridBagLayout());   // centre la pilule verticalement
        badge.setOpaque(false);
        badge.add(badgeStock(p.getStock()));
        milieu.add(badge, BorderLayout.EAST);
        carte.add(milieu, BorderLayout.CENTER);

        // quantité + bouton commander
        JPanel bas = new JPanel(new BorderLayout(10, 0));
        bas.setOpaque(false);
        boolean disponible = p.getStock() > 0;
        Selecteur quantite = new Selecteur(Math.max(1, p.getStock()));
        quantite.setEnabled(disponible);
        Bouton commander;
        if (disponible) {
            commander = boutonPrincipal("Commander", Picto.PANIER);
            commander.addActionListener(e -> commander(p, quantite.valeur()));
            commander.dansCarte = true;
            composantsActifs.add(commander);
        } else {
            commander = new Bouton("Épuisé", null, null, GRIS_CLAIR, BORDURE);
            commander.setEnabled(false);
            commander.setCursor(Cursor.getDefaultCursor());
        }
        bas.add(quantite, BorderLayout.WEST);
        bas.add(commander, BorderLayout.CENTER);
        carte.add(bas, BorderLayout.SOUTH);
        return carte;
    }

    private JComponent badgeStock(int stock) {
        if (stock <= 0) {
            return new Pilule("Rupture", ROUGE);
        } else if (stock <= SEUIL_STOCK_FAIBLE) {
            return new Pilule("Plus que " + stock, ORANGE);
        }
        return new Pilule(stock + " en stock", VERT);
    }

    private void remplirGrille() {
        String filtre = recherche.getText().trim().toLowerCase(Locale.ROOT);
        composantsActifs.removeIf(c -> c instanceof Bouton && ((Bouton) c).dansCarte);
        grille.removeAll();
        int affiches = 0;
        for (Produit p : catalogue) {
            if (filtre.isEmpty() || p.getNom().toLowerCase(Locale.ROOT).contains(filtre)) {
                if (affiches == 0) {
                    grille.setLayout(new GridLayout(0, 3, 16, 16));
                }
                grille.add(carteProduit(p));
                affiches++;
            }
        }
        if (affiches == 0) {
            grille.setLayout(new BorderLayout());
            JLabel vide = new JLabel(catalogue.isEmpty()
                    ? "La boutique n'a encore aucun produit."
                    : "Aucun produit ne correspond à « " + recherche.getText().trim() + " ».",
                    SwingConstants.CENTER);
            vide.setForeground(TEXTE_DOUX);
            vide.setBorder(new EmptyBorder(80, 0, 0, 0));
            grille.add(vide);
        }
        long dispo = catalogue.stream().filter(p -> p.getStock() > 0).count();
        sousTitreCatalogue.setText(catalogue.size() + " produit(s), " + dispo + " disponible(s)");
        grille.revalidate();
        grille.repaint();
    }

    // =====================================================================
    // Actions
    // =====================================================================

    private void afficherCatalogue() {
        selectionnerMenu(navCatalogue);
        pagesLayout.show(pages, "catalogue");
        actualiser();
    }

    private void actualiser() {
        executer(reseau::lister, produits -> {
            catalogue.clear();
            catalogue.addAll(produits);
            catalogue.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
            remplirGrille();
            if (minuterieMessage == null || !minuterieMessage.isRunning()) {
                afficherMessage(produits.size() + " produit(s) chargé(s).", TEXTE_DOUX);
            }
        });
    }

    private void commander(Produit produit, int quantite) {
        executer(() -> reseau.commander(produit.getId(), quantite), idCommande -> {
            afficherMessage("Commande n°" + idCommande + " enregistrée : " + quantite + " × "
                    + produit.getNom() + " (" + prix((long) quantite * produit.getPrix()) + ")", VERT);
            actualiser(); // le stock a changé
        });
    }

    private void voirMesCommandes() {
        selectionnerMenu(navCommandes);
        pagesLayout.show(pages, "commandes");
        // on relit aussi le catalogue pour afficher le nom et le prix des produits
        executer(() -> new Object[]{reseau.lister(), reseau.mesCommandes()}, resultat -> {
            @SuppressWarnings("unchecked")
            List<Produit> produits = (List<Produit>) resultat[0];
            @SuppressWarnings("unchecked")
            List<Commande> commandes = (List<Commande>) resultat[1];
            Map<Integer, Produit> parId = new HashMap<>();
            for (Produit p : produits) {
                parId.put(p.getId(), p);
            }
            modeleCommandes.setRowCount(0);
            int articles = 0;
            long total = 0;
            for (int i = commandes.size() - 1; i >= 0; i--) {   // la plus récente en haut
                Commande c = commandes.get(i);
                Produit p = parId.get(c.getIdProduit());
                String nom = p == null ? "Produit " + c.getIdProduit() : p.getNom();
                String unitaire = p == null ? "—" : prix(p.getPrix());
                String sousTotal = p == null ? "—" : prix((long) p.getPrix() * c.getQuantite());
                modeleCommandes.addRow(new Object[]{"#" + c.getId(), nom, unitaire, c.getQuantite(), sousTotal});
                articles += c.getQuantite();
                if (p != null) {
                    total += (long) p.getPrix() * c.getQuantite();
                }
            }
            valeurNbCommandes.setText(String.valueOf(commandes.size()));
            valeurArticles.setText(String.valueOf(articles));
            valeurDepense.setText(prix(total));
            afficherMessage(commandes.isEmpty() ? "Vous n'avez encore passé aucune commande."
                    : commandes.size() + " commande(s) trouvée(s).", TEXTE_DOUX);
        });
    }

    private void seDeconnecter() {
        reseau.fermer();
        dispose();
        SwingUtilities.invokeLater(FenetreClient::ouvrirConnexion);
    }

    // =====================================================================
    // Appels réseau
    // =====================================================================

    /** Exécute un appel réseau hors du thread Swing, puis traite le résultat dans le thread Swing. */
    private <T> void executer(Callable<T> tache, Consumer<T> succes) {
        activerBoutons(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return tache.call();
            }

            @Override
            protected void done() {
                activerBoutons(true);
                setCursor(Cursor.getDefaultCursor());
                try {
                    succes.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    gererErreur(e.getCause());
                }
            }
        }.execute();
    }

    private void gererErreur(Throwable cause) {
        if (cause instanceof ErreurServeurException) {
            // Réponse ERREUR;message du serveur (stock insuffisant, produit inconnu...)
            afficherMessage("Refusé par le serveur : " + cause.getMessage(), ROUGE);
            actualiser();
        } else if (cause instanceof IOException) {
            afficherMessage("Connexion au serveur perdue (" + cause.getMessage() + ").", ROUGE);
            JOptionPane.showMessageDialog(this,
                    "Connexion au serveur perdue : " + cause.getMessage(),
                    "Erreur réseau", JOptionPane.ERROR_MESSAGE);
            for (JComponent c : composantsActifs) {
                c.setEnabled(false);
            }
            navCatalogue.setEnabled(false);
            navCommandes.setEnabled(false);
            composantsActifs.clear();
        } else {
            afficherMessage("Erreur inattendue : " + cause, ROUGE);
        }
    }

    private void activerBoutons(boolean actif) {
        for (JComponent c : composantsActifs) {
            c.setEnabled(actif);
        }
    }

    /** Message dans la barre du bas ; succès (vert) et erreurs (rouge) restent en couleur 6 s. */
    private void afficherMessage(String texte, Color couleur) {
        message.setText(texte);
        message.setForeground(couleur == TEXTE_DOUX ? TEXTE_DOUX : couleur.darker());
        pastille.setIcon(new Puce(couleur == TEXTE_DOUX ? GRIS_CLAIR : couleur));
        if (minuterieMessage != null) {
            minuterieMessage.stop();
        }
        if (couleur != TEXTE_DOUX) {
            minuterieMessage = new Timer(6000, e -> {
                message.setForeground(TEXTE_DOUX);
                pastille.setIcon(new Puce(GRIS_CLAIR));
            });
            minuterieMessage.setRepeats(false);
            minuterieMessage.start();
        }
    }

    // =====================================================================
    // Petites aides
    // =====================================================================

    private static String prix(long montant) {
        return FORMAT_PRIX.format(montant) + " DA";
    }

    private void selectionnerMenu(Bouton actif) {
        for (Bouton b : new Bouton[]{navCatalogue, navCommandes}) {
            b.setFond(b == actif ? ACCENT : null);
            b.setFont(b.getFont().deriveFont(b == actif ? Font.BOLD : Font.PLAIN));
        }
    }

    private static Component aGauche(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    private static JPanel blocTitre(String titre, JLabel sousTitre) {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 2));
        p.setOpaque(false);
        JLabel t = new JLabel(titre);
        t.setForeground(TEXTE);
        t.setFont(t.getFont().deriveFont(Font.BOLD, 26f));
        sousTitre.setForeground(TEXTE_DOUX);
        p.add(t);
        p.add(sousTitre);
        return p;
    }

    private JComponent enveloppeRecherche() {
        JPanel p = new JPanel(new BorderLayout(8, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = lisse(g);
                g2.setColor(Color.WHITE);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
                g2.setColor(recherche.hasFocus() ? ACCENT : BORDURE);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(7, 12, 7, 12));
        p.setPreferredSize(new Dimension(260, 38));
        p.add(new JLabel(new Icone(Picto.LOUPE, 16, GRIS_CLAIR)), BorderLayout.WEST);
        recherche.setBorder(null);
        recherche.setOpaque(false);
        recherche.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { p.repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { p.repaint(); }
        });
        p.add(recherche, BorderLayout.CENTER);
        return p;
    }

    private static JPanel carteStat(String libelle, JLabel valeur, Color couleur) {
        Carte carte = new Carte();
        carte.setLayout(new BorderLayout(0, 6));
        carte.setBorder(new EmptyBorder(16, 18, 18, 18));
        JLabel nom = new JLabel(libelle, new Puce(couleur), SwingConstants.LEFT);
        nom.setIconTextGap(8);
        nom.setForeground(TEXTE_DOUX);
        valeur.setForeground(TEXTE);
        valeur.setFont(valeur.getFont().deriveFont(Font.BOLD, 26f));
        carte.add(nom, BorderLayout.NORTH);
        carte.add(valeur, BorderLayout.CENTER);
        return carte;
    }

    private static void configurerTable(JTable table) {
        table.setRowHeight(42);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(0xF0F2F5));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        DefaultTableCellRenderer rendu = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc,
                                                           int ligne, int col) {
                super.getTableCellRendererComponent(t, v, false, false, ligne, col);
                setBorder(new EmptyBorder(0, 18, 0, 18));
                setBackground(Color.WHITE);
                setForeground(col == 0 ? TEXTE_DOUX : TEXTE);
                setFont(t.getFont().deriveFont(col == 1 || col == 4 ? Font.BOLD : Font.PLAIN));
                setHorizontalAlignment(col >= 2 ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return this;
            }
        };
        table.setDefaultRenderer(Object.class, rendu);
        JTableHeader entete = table.getTableHeader();
        entete.setReorderingAllowed(false);
        entete.setResizingAllowed(false);
        entete.setPreferredSize(new Dimension(0, 40));
        entete.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc,
                                                           int ligne, int col) {
                super.getTableCellRendererComponent(t, v, false, false, ligne, col);
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, BORDURE),
                        new EmptyBorder(0, 18, 0, 18)));
                setOpaque(true);
                setBackground(new Color(0xF9FAFB));
                setForeground(TEXTE_DOUX);
                setFont(t.getFont().deriveFont(Font.BOLD, 12f));
                setText(String.valueOf(v).toUpperCase(Locale.FRANCE));
                setHorizontalAlignment(col >= 2 ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return this;
            }
        });
        table.getColumnModel().getColumn(0).setPreferredWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(280);
    }

    private static Bouton boutonMenu(String texte, Picto picto) {
        Bouton b = new Bouton(texte, null, SOMBRE_SURVOL, Color.WHITE, null);
        b.setIcon(new Icone(picto, 18, Color.WHITE));
        b.setBorder(new EmptyBorder(9, 12, 9, 12));
        b.menu = true;
        return b;
    }

    private static Bouton boutonPrincipal(String texte, Picto picto) {
        Bouton b = new Bouton(texte, ACCENT, ACCENT_SURVOL, Color.WHITE, null);
        if (picto != null) {
            b.setIcon(new Icone(picto, 16, Color.WHITE));
            b.setDisabledIcon(new Icone(picto, 16, GRIS_CLAIR));
        }
        b.setFont(b.getFont().deriveFont(Font.BOLD));
        return b;
    }

    private static Bouton boutonSecondaire(String texte, Picto picto) {
        Bouton b = new Bouton(texte, Color.WHITE, new Color(0xF3F4F6), TEXTE, BORDURE);
        b.setIcon(new Icone(picto, 16, TEXTE));
        return b;
    }

    private static Graphics2D lisse(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g2;
    }

    /** Même police que FenetreAdmin. */
    private static void appliquerPolice() {
        String famille = "Dialog";
        List<String> installees = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String candidate : new String[]{"Segoe UI", "Inter", "Helvetica Neue", "SF Pro Text",
                "Ubuntu", "Cantarell", "Noto Sans", "DejaVu Sans"}) {
            if (installees.contains(candidate)) {
                famille = candidate;
                break;
            }
        }
        for (Object cle : java.util.Collections.list(UIManager.getDefaults().keys())) {
            Object valeur = UIManager.get(cle);
            if (valeur instanceof FontUIResource) {
                FontUIResource f = (FontUIResource) valeur;
                UIManager.put(cle, new FontUIResource(famille, f.getStyle(), Math.max(13, f.getSize())));
            }
        }
    }

    // =====================================================================
    // Composants dessinés à la main (même rendu sous Windows, Linux et macOS)
    // =====================================================================

    /** Panneau blanc à coins arrondis, bordure fine et ombre légère. */
    private static class Carte extends JPanel {
        Carte() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            g2.setColor(new Color(0, 0, 0, 12));
            g2.fill(new RoundRectangle2D.Float(0, 2, getWidth() - 1, getHeight() - 2, 14, 14));
            g2.setColor(Color.WHITE);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 3, 14, 14));
            g2.setColor(BORDURE);
            g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 3, 14, 14));
            g2.dispose();
        }
    }

    private static class BordureArrondie extends javax.swing.border.AbstractBorder {
        private final Color couleur;
        private final int rayon;

        BordureArrondie(Color couleur, int rayon) {
            this.couleur = couleur;
            this.rayon = rayon;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = lisse(g);
            g2.setColor(couleur);
            g2.draw(new RoundRectangle2D.Float(x, y, w - 1, h - 1, rayon, rayon));
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(2, 2, 2, 2);
        }
    }

    /** Bouton arrondi dessiné à la main. fond == null : transparent. */
    private static class Bouton extends JButton {
        private static final Color FOND_DESACTIVE = new Color(0xE5E7EB);
        private Color fond;
        private final Color survol;
        private final Color bordure;
        boolean dansCarte;   // bouton d'une carte produit (recréé à chaque actualisation)
        boolean menu;        // bouton du menu latéral

        Bouton(String texte, Color fond, Color survol, Color couleurTexte, Color bordure) {
            super(texte);
            this.fond = fond;
            this.survol = survol;
            this.bordure = bordure;
            setForeground(couleurTexte);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setIconTextGap(8);
            setBorder(new EmptyBorder(8, 16, 8, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setFond(Color nouveau) {
            fond = nouveau;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            Color c;
            if (!isEnabled()) {
                c = (fond == null || menu) ? fond : FOND_DESACTIVE;
            } else if ((getModel().isRollover() || getModel().isPressed()) && !(menu && fond != null)) {
                c = survol;
            } else {
                c = fond;
            }
            if (c != null) {
                g2.setColor(c);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
            }
            if (bordure != null) {
                g2.setColor(bordure);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Sélecteur de quantité « − 1 + », borné entre 1 et le stock. */
    private static class Selecteur extends JPanel {
        private final JLabel affichage = new JLabel("1", SwingConstants.CENTER);
        private final Bouton moins = new Bouton("−", null, new Color(0xF3F4F6), TEXTE, null);
        private final Bouton plus = new Bouton("+", null, new Color(0xF3F4F6), TEXTE, null);
        private final int max;
        private int n = 1;

        Selecteur(int max) {
            super(new BorderLayout());
            this.max = max;
            setOpaque(false);
            setBorder(new EmptyBorder(1, 1, 1, 1));
            for (Bouton b : new Bouton[]{moins, plus}) {
                b.setBorder(new EmptyBorder(6, 11, 6, 11));
                b.setFont(b.getFont().deriveFont(Font.BOLD, 15f));
            }
            affichage.setPreferredSize(new Dimension(28, 0));
            affichage.setForeground(TEXTE);
            affichage.setFont(affichage.getFont().deriveFont(Font.BOLD));
            add(moins, BorderLayout.WEST);
            add(affichage, BorderLayout.CENTER);
            add(plus, BorderLayout.EAST);
            moins.addActionListener(e -> changer(-1));
            plus.addActionListener(e -> changer(+1));
            changer(0);
        }

        private void changer(int delta) {
            n = Math.max(1, Math.min(max, n + delta));
            affichage.setText(String.valueOf(n));
            moins.setEnabled(isEnabled() && n > 1);
            plus.setEnabled(isEnabled() && n < max);
        }

        int valeur() {
            return n;
        }

        @Override
        public void setEnabled(boolean actif) {
            super.setEnabled(actif);
            affichage.setForeground(actif ? TEXTE : GRIS_CLAIR);
            changer(0);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            g2.setColor(BORDURE);
            g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
            g2.dispose();
        }
    }

    /** Étiquette en forme de pilule colorée (état du stock). */
    private static class Pilule extends JLabel {
        private final Color couleur;

        Pilule(String texte, Color couleur) {
            super(texte);
            this.couleur = couleur;
            setForeground(couleur.darker());
            setFont(getFont().deriveFont(Font.BOLD, 12f));
            setBorder(new EmptyBorder(4, 10, 4, 10));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            g2.setColor(new Color(couleur.getRed(), couleur.getGreen(), couleur.getBlue(), 30));
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Carré coloré avec l'initiale du produit. */
    private static class Vignette extends JComponent {
        private final String lettre;
        private final Color couleur;

        Vignette(String nom, Color couleur) {
            this.lettre = nom.isEmpty() ? "?" : nom.substring(0, 1).toUpperCase(Locale.FRANCE);
            this.couleur = couleur;
            setPreferredSize(new Dimension(46, 46));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            g2.setColor(new Color(couleur.getRed(), couleur.getGreen(), couleur.getBlue(), 30));
            g2.fill(new RoundRectangle2D.Float(0, 0, 46, 46, 12, 12));
            g2.setColor(couleur);
            g2.setFont(getFont().deriveFont(Font.BOLD, 20f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(lettre, (46 - fm.stringWidth(lettre)) / 2f,
                    (46 - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    /** Rond avec l'initiale du client. */
    private static class Avatar extends JComponent {
        private final String lettre;

        Avatar(String nom) {
            this.lettre = nom.isEmpty() ? "?" : nom.substring(0, 1).toUpperCase(Locale.FRANCE);
            setPreferredSize(new Dimension(38, 38));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            float y = (getHeight() - 38) / 2f;
            g2.setColor(ACCENT);
            g2.fill(new Ellipse2D.Float(0, y, 38, 38));
            g2.setColor(Color.WHITE);
            g2.setFont(getFont().deriveFont(Font.BOLD, 16f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(lettre, (38 - fm.stringWidth(lettre)) / 2f,
                    y + (38 - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    /** Petit point de couleur. */
    private static class Puce implements Icon {
        private final Color couleur;

        Puce(Color couleur) {
            this.couleur = couleur;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = lisse(g);
            g2.setColor(couleur);
            g2.fill(new Ellipse2D.Float(x + 1, y + 1, 8, 8));
            g2.dispose();
        }

        @Override public int getIconWidth() { return 10; }
        @Override public int getIconHeight() { return 10; }
    }

    private enum Picto { GRILLE, DOCUMENT, PANIER, ACTUALISER, LOUPE, SORTIE }

    /** Pictogrammes vectoriels (aucune image à fournir). */
    private static class Icone implements Icon {
        private final Picto type;
        private final int taille;
        private final Color couleur;

        Icone(Picto type, int taille, Color couleur) {
            this.type = type;
            this.taille = taille;
            this.couleur = couleur;
        }

        @Override public int getIconWidth() { return taille; }
        @Override public int getIconHeight() { return taille; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = lisse(g);
            g2.translate(x, y);
            float s = taille / 24f;
            g2.scale(s, s);
            g2.setColor(couleur);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (type) {
                case GRILLE -> {
                    g2.draw(new RoundRectangle2D.Float(3, 3, 7, 7, 2, 2));
                    g2.draw(new RoundRectangle2D.Float(14, 3, 7, 7, 2, 2));
                    g2.draw(new RoundRectangle2D.Float(3, 14, 7, 7, 2, 2));
                    g2.draw(new RoundRectangle2D.Float(14, 14, 7, 7, 2, 2));
                }
                case DOCUMENT -> {
                    g2.draw(new RoundRectangle2D.Float(5, 2.5f, 14, 19, 3, 3));
                    g2.draw(new Line2D.Float(9, 8, 15, 8));
                    g2.draw(new Line2D.Float(9, 12, 15, 12));
                    g2.draw(new Line2D.Float(9, 16, 13, 16));
                }
                case PANIER -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(2, 3);
                    p.lineTo(5, 3);
                    p.lineTo(7.5f, 15);
                    p.lineTo(19, 15);
                    p.lineTo(21, 7);
                    p.lineTo(6, 7);
                    g2.draw(p);
                    g2.fill(new Ellipse2D.Float(7.5f, 18, 3, 3));
                    g2.fill(new Ellipse2D.Float(16, 18, 3, 3));
                }
                case ACTUALISER -> {
                    g2.draw(new Arc2D.Float(4, 4, 16, 16, 60, 290, Arc2D.OPEN));
                    Path2D p = new Path2D.Float();
                    p.moveTo(15, 2.5f);
                    p.lineTo(17.5f, 5.5f);
                    p.lineTo(14, 7.5f);
                    g2.draw(p);
                }
                case LOUPE -> {
                    g2.draw(new Ellipse2D.Float(3, 3, 13, 13));
                    g2.draw(new Line2D.Float(14.5f, 14.5f, 21, 21));
                }
                case SORTIE -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(10, 3);
                    p.lineTo(4, 3);
                    p.lineTo(4, 21);
                    p.lineTo(10, 21);
                    g2.draw(p);
                    g2.draw(new Line2D.Float(9, 12, 21, 12));
                    Path2D f = new Path2D.Float();
                    f.moveTo(17, 8);
                    f.lineTo(21, 12);
                    f.lineTo(17, 16);
                    g2.draw(f);
                }
            }
            g2.dispose();
        }
    }

    /** Champ texte avec un texte d'aide grisé tant qu'il est vide. */
    private static class ChampIndice extends JTextField {
        private final String indice;

        ChampIndice(String indice) {
            this.indice = indice;
            setForeground(TEXTE);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty()) {
                Graphics2D g2 = lisse(g);
                g2.setColor(GRIS_CLAIR);
                g2.setFont(getFont());
                Insets i = getInsets();
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(indice, i.left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    // =====================================================================
    // Connexion et lancement
    // =====================================================================

    /** Fenêtre de connexion : saisie du nom, puis CONNECTER;nom en arrière-plan. */
    private static void ouvrirConnexion() {
        JDialog d = new JDialog((Frame) null, "Connexion – Boutique", true);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel fond = new JPanel(new GridBagLayout());
        fond.setBackground(FOND);
        fond.setBorder(new EmptyBorder(28, 28, 28, 28));

        Carte carte = new Carte();
        carte.setLayout(new BoxLayout(carte, BoxLayout.Y_AXIS));
        carte.setBorder(new EmptyBorder(28, 30, 28, 30));

        JLabel logo = new JLabel(new Icone(Picto.PANIER, 32, ACCENT));
        JLabel titre = new JLabel("Bienvenue dans la boutique");
        titre.setForeground(TEXTE);
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 20f));
        JLabel sous = new JLabel("Entrez votre nom pour commencer vos achats.");
        sous.setForeground(TEXTE_DOUX);
        JLabel etiquette = new JLabel("Nom");
        etiquette.setForeground(TEXTE);
        etiquette.setFont(etiquette.getFont().deriveFont(Font.BOLD, 12f));

        ChampIndice champ = new ChampIndice("ex. amine");
        champ.setBorder(BorderFactory.createCompoundBorder(new BordureArrondie(BORDURE, 10),
                new EmptyBorder(8, 12, 8, 12)));
        champ.setPreferredSize(new Dimension(330, 42));
        champ.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        JLabel erreur = new JLabel(" ");
        erreur.setForeground(ROUGE);
        erreur.setFont(erreur.getFont().deriveFont(12f));
        Bouton entrer = boutonPrincipal("Se connecter", null);
        entrer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        entrer.setHorizontalAlignment(SwingConstants.CENTER);

        for (JComponent c : new JComponent[]{logo, titre, sous, etiquette, champ, erreur, entrer}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
        }
        carte.add(logo);
        carte.add(Box.createVerticalStrut(14));
        carte.add(titre);
        carte.add(Box.createVerticalStrut(4));
        carte.add(sous);
        carte.add(Box.createVerticalStrut(22));
        carte.add(etiquette);
        carte.add(Box.createVerticalStrut(6));
        carte.add(champ);
        carte.add(Box.createVerticalStrut(6));
        carte.add(erreur);
        carte.add(Box.createVerticalStrut(10));
        carte.add(entrer);
        fond.add(carte);
        d.setContentPane(fond);

        Runnable connecter = () -> {
            String nom = champ.getText().trim();
            if (nom.isEmpty() || nom.contains(";")) {
                erreur.setText("Nom invalide (vide ou contenant « ; »).");
                return;
            }
            if ("admin".equals(nom)) {
                erreur.setText("Le compte admin se connecte depuis FenetreAdmin.");
                return;
            }
            erreur.setText(" ");
            entrer.setEnabled(false);
            entrer.setText("Connexion…");
            ClientReseau reseau = new ClientReseau();
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    reseau.connecter(HOTE, PORT, nom);
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();
                        d.dispose();
                        FenetreClient f = new FenetreClient(reseau, nom);
                        f.setVisible(true);
                        f.actualiser();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } catch (ExecutionException e) {
                        erreur.setText("Connexion impossible : " + e.getCause().getMessage());
                        entrer.setEnabled(true);
                        entrer.setText("Se connecter");
                    }
                }
            }.execute();
        };
        entrer.addActionListener(e -> connecter.run());
        champ.addActionListener(e -> connecter.run());

        d.pack();
        d.setResizable(false);
        d.setLocationRelativeTo(null);
        d.setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(FenetreClient::ouvrirConnexion);
    }
}
