package boutique.client;

import boutique.client.Theme.Bouton;
import boutique.client.Theme.Carte;
import boutique.client.Theme.Pictogramme;
import boutique.client.Theme.Pilule;
import boutique.client.Theme.Puce;
import boutique.client.Theme.Style;
import boutique.modele.Commande;
import boutique.modele.Produit;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Interface d'achat du client (Membre 4).
 * Tous les appels réseau passent par un SwingWorker pour ne pas figer l'interface.
 *
 * Utilise ClientReseau (Membre 3) : connecter(hote, port, nom), lister(), commander(id, qte),
 * mesCommandes(), fermer().
 * Utilise EcouteurServeur (Membre 6) : mises à jour en direct envoyées par le serveur.
 * Apparence : Theme.java (thème sombre commun avec FenetreAdmin).
 */
public class FenetreClient extends JFrame {

    private static final long serialVersionUID = 4L;

    static {
        Theme.installer();
    }

    private static final String HOTE = "localhost";
    private static final int PORT = 5000;
    private static final int SEUIL_STOCK_FAIBLE = 5;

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
    private final Map<Integer, Integer> quantitesChoisies = new HashMap<>();   // gardées entre deux mises à jour
    private final Set<Integer> produitsModifies = new HashSet<>();            // cartes mises en évidence
    private final Map<Integer, String> nomsConnus = new HashMap<>();          // noms annoncés avant rechargement
    private final EcouteurServeur ecouteur = new EcouteurServeur();
    private Timer rafraichissement;     // regroupe les annonces qui arrivent en rafale
    private Timer finEvidence;
    private Timer minuterieMessage;

    // ----- composants -----
    private final CardLayout pagesLayout = new CardLayout();
    private final JPanel pages = new JPanel(pagesLayout);
    private final Bouton navCatalogue = boutonMenu("Catalogue", Pictogramme.GRILLE);
    private final Bouton navCommandes = boutonMenu("Mes commandes", Pictogramme.DOCUMENT);
    private final JPanel grille = new JPanel(new GridLayout(0, 3, 18, 18));
    private int colonnes = 3;
    private final JLabel sousTitreCatalogue = new Theme.Etiquette(" ");
    private final Theme.ChampIndice recherche = new Theme.ChampIndice("Rechercher un produit…", 16);
    private final Pilule piluleDirect = new Pilule("Connexion…", Theme.TEXTE_PALE);
    private final Pilule piluleDirectMenu = new Pilule("Connexion…", Theme.TEXTE_PALE);

    // statistiques (identiques sur les deux pages)
    private final JLabel[] valeursDisponibles = {new Theme.Etiquette("0"), new Theme.Etiquette("0")};
    private final JLabel[] valeursCommandes = {new Theme.Etiquette("0"), new Theme.Etiquette("0")};
    private final JLabel[] valeursDepense = {new Theme.Etiquette("0 DA"), new Theme.Etiquette("0 DA")};
    private final JLabel valeurArticles = new Theme.Etiquette("0");

    private final DefaultTableModel modeleCommandes = new DefaultTableModel(
            new Object[]{"N°", "Produit", "Prix unitaire", "Quantité", "Total", "État"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableCommandes = new JTable(modeleCommandes);

    private final JLabel message = new Theme.Etiquette(" ");

    public FenetreClient(ClientReseau reseau, String nomClient) {
        super("Boutique en ligne – " + nomClient);
        this.reseau = reseau;
        this.nomClient = nomClient;

        Theme.Fond contenu = new Theme.Fond(new BorderLayout());
        contenu.add(creerMenu(), BorderLayout.WEST);
        pages.setOpaque(false);
        pages.add(creerPageCatalogue(), "catalogue");
        pages.add(creerPageCommandes(), "commandes");
        contenu.add(pages, BorderLayout.CENTER);
        contenu.add(creerBarreMessage(), BorderLayout.SOUTH);
        setContentPane(contenu);

        navCatalogue.addActionListener(e -> afficher("catalogue"));
        navCommandes.addActionListener(e -> afficher("commandes"));
        afficher("catalogue");

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                ecouteur.arreter();
                reseau.fermer();
                dispose();
                System.exit(0);
            }
        });
        setMinimumSize(new Dimension(800, 640));
        setSize(1260, 800);
        setLocationRelativeTo(null);

        // mises à jour en direct : deuxième connexion qui reçoit les annonces du serveur
        ecouteur.demarrer(HOTE, PORT, nomClient, this::surEvenement, this::surEtatDirect);
    }

    // =====================================================================
    // Construction de l'interface
    // =====================================================================

    private JPanel creerMenu() {
        Carte menu = new Carte(new BorderLayout(), 24);
        menu.fondHaut = new Color(0x18131B);
        menu.fondBas = Theme.PANNEAU;
        menu.setPreferredSize(new Dimension(232, 0));
        menu.setBorder(new EmptyBorder(24, 16, 18, 16));

        JPanel haut = new JPanel();
        haut.setOpaque(false);
        haut.setLayout(new BoxLayout(haut, BoxLayout.Y_AXIS));
        JLabel titre = Theme.texte("Boutique", 21f, true, Theme.TEXTE);
        titre.setIcon(new Pictogramme(Pictogramme.BOITE, 24, Theme.ROSE));
        titre.setIconTextGap(10);
        JLabel sousTitre = Theme.texte("Espace client", 13f, false, Theme.TEXTE_PALE);
        sousTitre.setBorder(new EmptyBorder(4, 34, 28, 0));
        haut.add(aGauche(titre));
        haut.add(aGauche(sousTitre));
        for (Bouton b : new Bouton[]{navCatalogue, navCommandes}) {
            b.setAlignmentX(LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            haut.add(b);
            haut.add(Box.createVerticalStrut(6));
        }
        menu.add(haut, BorderLayout.NORTH);

        // carte du client en bas du menu
        JPanel bas = new JPanel();
        bas.setOpaque(false);
        bas.setLayout(new BoxLayout(bas, BoxLayout.Y_AXIS));

        Carte profil = new Carte(new BorderLayout(10, 0), 16);
        profil.fondHaut = Theme.SURFACE;
        profil.fondBas = Theme.SURFACE;
        profil.setBorder(new EmptyBorder(10, 10, 10, 10));
        profil.add(new Theme.Avatar(nomClient, 38), BorderLayout.WEST);
        JPanel textes = new JPanel(new GridLayout(2, 1, 0, 2));
        textes.setOpaque(false);
        textes.add(Theme.texte(nomClient, 14f, true, Theme.TEXTE));
        JPanel ligneDirect = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        ligneDirect.setOpaque(false);
        piluleDirectMenu.setFont(piluleDirectMenu.getFont().deriveFont(11f));
        piluleDirectMenu.setBorder(new EmptyBorder(2, 8, 2, 8));
        ligneDirect.add(piluleDirectMenu);
        textes.add(ligneDirect);
        profil.add(textes, BorderLayout.CENTER);
        profil.setAlignmentX(LEFT_ALIGNMENT);
        profil.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        Bouton deconnexion = new Bouton("Se déconnecter", Style.DANGER);
        deconnexion.setIcon(new Pictogramme(Pictogramme.SORTIE, 16, Theme.ROUGE));
        deconnexion.setAlignmentX(LEFT_ALIGNMENT);
        deconnexion.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        deconnexion.setHorizontalAlignment(SwingConstants.LEFT);
        deconnexion.addActionListener(e -> seDeconnecter());

        bas.add(profil);
        bas.add(Box.createVerticalStrut(10));
        bas.add(deconnexion);
        menu.add(bas, BorderLayout.SOUTH);

        JPanel marge = new JPanel(new BorderLayout());   // le menu flotte comme une carte
        marge.setOpaque(false);
        marge.setBorder(new EmptyBorder(14, 14, 14, 0));
        marge.add(menu);
        return marge;
    }

    /** En-tête commun : grand titre à gauche, outils à droite. */
    private JPanel entete(JComponent titre, JLabel sousTitre, JComponent... outils) {
        JPanel entete = new JPanel(new EnteteAdaptatif());
        entete.setOpaque(false);
        JPanel textes = new JPanel(new GridLayout(2, 1, 0, 2));
        textes.setOpaque(false);
        sousTitre.setForeground(Theme.TEXTE_DOUX);
        textes.add(titre);
        textes.add(sousTitre);
        entete.add(textes);
        JPanel droite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        droite.setOpaque(false);
        for (JComponent c : outils) {
            droite.add(c);
        }
        entete.add(droite);
        return entete;
    }

    /**
     * En-tête qui s'adapte à la largeur : titre à gauche et outils à droite si la place suffit,
     * sinon les outils passent sous le titre (fenêtre étroite, deux fenêtres côte à côte...).
     */
    private static class EnteteAdaptatif implements LayoutManager {
        private static final int ECART = 16;
        private int derniereLargeur = -1;

        private static int largeurUtile(Container parent) {
            Insets i = parent.getInsets();
            return parent.getWidth() - i.left - i.right;
        }

        private static boolean surUneLigne(Container parent) {
            int largeur = largeurUtile(parent);
            return largeur <= 0 || parent.getComponent(0).getPreferredSize().width + ECART
                    + parent.getComponent(1).getPreferredSize().width <= largeur;
        }

        /** Hauteur des outils (FlowLayout) quand ils doivent tenir dans la largeur donnée, sur plusieurs rangs. */
        private static int hauteurOutils(Container outils, int largeur) {
            FlowLayout f = (FlowLayout) outils.getLayout();
            int x = 0;
            int rang = 0;
            int total = f.getVgap();
            for (Component c : outils.getComponents()) {
                Dimension d = c.getPreferredSize();
                if (x > 0 && x + f.getHgap() + d.width > largeur) {
                    total += rang + f.getVgap();
                    x = 0;
                    rang = 0;
                }
                x += f.getHgap() + d.width;
                rang = Math.max(rang, d.height);
            }
            return total + rang + f.getVgap();
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Dimension t = parent.getComponent(0).getPreferredSize();
            Container outils = (Container) parent.getComponent(1);
            Dimension o = outils.getPreferredSize();
            Insets i = parent.getInsets();
            if (surUneLigne(parent)) {
                return new Dimension(t.width + ECART + o.width + i.left + i.right,
                        Math.max(t.height, o.height) + i.top + i.bottom);
            }
            int w = largeurUtile(parent) + 20;
            return new Dimension(Math.max(t.width, 0) + i.left + i.right,
                    t.height + 4 + hauteurOutils(outils, w) + i.top + i.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(0, preferredLayoutSize(parent).height);
        }

        @Override
        public void layoutContainer(Container parent) {
            Component titre = parent.getComponent(0);
            Container outils = (Container) parent.getComponent(1);
            FlowLayout flux = (FlowLayout) outils.getLayout();
            Insets i = parent.getInsets();
            int w = largeurUtile(parent);
            Dimension t = titre.getPreferredSize();
            Dimension o = outils.getPreferredSize();
            if (surUneLigne(parent)) {
                flux.setAlignment(FlowLayout.RIGHT);
                int h = Math.max(t.height, o.height);
                titre.setBounds(i.left, i.top + (h - t.height) / 2, t.width, t.height);
                outils.setBounds(i.left + w - o.width, i.top + (h - o.height) / 2, o.width, o.height);
            } else {
                flux.setAlignment(FlowLayout.LEFT);
                titre.setBounds(i.left, i.top, Math.min(t.width, w), t.height);
                outils.setBounds(i.left - 10, i.top + t.height + 4, w + 20, hauteurOutils(outils, w + 20));
            }
            // la hauteur voulue dépend de la largeur : on redemande une mise en page quand elle change
            if (parent.getWidth() != derniereLargeur) {
                derniereLargeur = parent.getWidth();
                SwingUtilities.invokeLater(() -> {
                    parent.revalidate();
                    parent.repaint();
                });
            }
        }

        @Override public void addLayoutComponent(String name, Component comp) { }
        @Override public void removeLayoutComponent(Component comp) { }
    }

    /** Ligne de 3 statistiques (index 0 : page catalogue, 1 : page commandes). */
    private JPanel ligneStats(int page, JLabel troisieme, String libelleTroisieme, Color couleurTroisieme) {
        JPanel stats = new JPanel(new GridLayout(1, 3, 16, 0));
        stats.setOpaque(false);
        stats.add(carteStat("Produits disponibles", valeursDisponibles[page], Theme.VERT));
        stats.add(carteStat("Mes commandes", valeursCommandes[page], Theme.BLEU));
        stats.add(carteStat(libelleTroisieme, troisieme, couleurTroisieme));
        return stats;
    }

    private JPanel creerPageCatalogue() {
        JPanel page = new JPanel(new BorderLayout(0, 18));
        page.setOpaque(false);
        page.setBorder(new EmptyBorder(22, 26, 8, 26));

        Bouton actualiser = new Bouton("Actualiser", Style.SECONDAIRE);
        actualiser.setIcon(new Pictogramme(Pictogramme.ACTUALISER, 16, Theme.ROSE));
        actualiser.addActionListener(e -> rafraichir());
        composantsActifs.add(actualiser);

        JPanel haut = new JPanel(new BorderLayout(0, 18));
        haut.setOpaque(false);
        haut.add(entete(Theme.titreAccueil("Bonjour, ", nomClient, 28f), sousTitreCatalogue,
                piluleDirect, Theme.enveloppeRecherche(recherche, 280), actualiser), BorderLayout.NORTH);
        haut.add(ligneStats(0, valeursDepense[0], "Total dépensé", Theme.ROSE), BorderLayout.CENTER);
        JLabel titreGrille = Theme.texte("Catalogue", 16f, true, Theme.TEXTE);
        titreGrille.setIcon(new Pictogramme(Pictogramme.ETINCELLE, 15, Theme.ROSE));
        titreGrille.setIconTextGap(8);
        haut.add(titreGrille, BorderLayout.SOUTH);
        page.add(haut, BorderLayout.NORTH);

        grille.setOpaque(false);
        JPanel conteneur = new LargeurDeLaVue();   // les cartes gardent leur hauteur, pas de défilement horizontal
        conteneur.setOpaque(false);
        conteneur.setBorder(new EmptyBorder(0, 0, 12, 4));
        conteneur.add(grille, BorderLayout.NORTH);
        JScrollPane defilement = Theme.defilant(conteneur, false);
        defilement.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        // nombre de colonnes selon la largeur disponible (1 à 4)
        defilement.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int largeur = defilement.getViewport().getWidth();
                int n = Math.max(1, Math.min(4, (largeur + 18) / (250 + 18)));
                if (n != colonnes) {
                    colonnes = n;
                    remplirGrille();
                }
            }
        });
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
        page.setOpaque(false);
        page.setBorder(new EmptyBorder(22, 26, 8, 26));

        JPanel haut = new JPanel(new BorderLayout(0, 18));
        haut.setOpaque(false);
        Pilule direct = new Pilule("Mise à jour automatique", Theme.ROSE);
        haut.add(entete(Theme.texte("Mes commandes", 28f, true, Theme.TEXTE),
                new Theme.Etiquette("Historique de vos achats, la plus récente en premier."), direct), BorderLayout.NORTH);
        JPanel stats = new JPanel(new GridLayout(1, 3, 16, 0));
        stats.setOpaque(false);
        stats.add(carteStat("Commandes", valeursCommandes[1], Theme.BLEU));
        stats.add(carteStat("Articles achetés", valeurArticles, Theme.VIOLET));
        stats.add(carteStat("Total dépensé", valeursDepense[1], Theme.ROSE));
        haut.add(stats, BorderLayout.CENTER);
        page.add(haut, BorderLayout.NORTH);

        configurerTable(tableCommandes);
        page.add(Theme.defilant(tableCommandes, true), BorderLayout.CENTER);
        return page;
    }

    private JPanel creerBarreMessage() {
        JPanel barre = new JPanel(new BorderLayout(8, 0));
        barre.setOpaque(false);
        barre.setBorder(new EmptyBorder(2, 272, 12, 26));
        message.setForeground(Theme.TEXTE_DOUX);
        message.setIcon(new Puce(Theme.TEXTE_PALE));
        message.setIconTextGap(8);
        barre.add(message, BorderLayout.CENTER);
        JLabel serveur = Theme.texte("Serveur " + HOTE + ":" + PORT, 12f, false, Theme.TEXTE_PALE);
        barre.add(serveur, BorderLayout.EAST);
        return barre;
    }

    // ----- carte d'un produit -----

    private JPanel carteProduit(Produit p) {
        Carte carte = new Carte(new BorderLayout(0, 16), 20);
        carte.evidence = produitsModifies.contains(p.getId());
        carte.setBorder(new EmptyBorder(18, 18, 18, 18));
        carte.setPreferredSize(new Dimension(260, 206));

        JPanel haut = new JPanel(new BorderLayout(12, 0));
        haut.setOpaque(false);
        haut.add(new Vignette(p.getNom(), Theme.TEINTES[Math.floorMod(p.getId() - 1, Theme.TEINTES.length)]),
                BorderLayout.WEST);
        JPanel noms = new JPanel(new GridLayout(2, 1));
        noms.setOpaque(false);
        JLabel nom = Theme.texte(p.getNom(), 15f, true, Theme.TEXTE);
        nom.setToolTipText(p.getNom());
        noms.add(nom);
        noms.add(Theme.texte(String.format("Réf. %03d", p.getId()), 12f, false, Theme.TEXTE_PALE));
        haut.add(noms, BorderLayout.CENTER);
        carte.add(haut, BorderLayout.NORTH);

        JPanel milieu = new JPanel(new BorderLayout());
        milieu.setOpaque(false);
        milieu.add(Theme.texte(prix(p.getPrix()), 23f, true, Theme.TEXTE), BorderLayout.WEST);
        JPanel badge = new JPanel(new GridBagLayout());   // centre la pilule verticalement
        badge.setOpaque(false);
        badge.add(badgeStock(p.getStock()));
        milieu.add(badge, BorderLayout.EAST);
        carte.add(milieu, BorderLayout.CENTER);

        // quantité + bouton commander
        JPanel bas = new JPanel(new BorderLayout(10, 0));
        bas.setOpaque(false);
        boolean disponible = p.getStock() > 0;
        Selecteur quantite = new Selecteur(Math.max(1, p.getStock()),
                quantitesChoisies.getOrDefault(p.getId(), 1), n -> quantitesChoisies.put(p.getId(), n));
        quantite.setEnabled(disponible);
        Bouton commander;
        if (disponible) {
            commander = new Bouton("Commander", Style.PRINCIPAL);
            commander.setIcon(new Pictogramme(Pictogramme.PANIER, 16, Theme.ROSE_TEXTE));
            commander.addActionListener(e -> commander(p, quantite.valeur()));
            commander.putClientProperty("carte", Boolean.TRUE);
            composantsActifs.add(commander);
        } else {
            commander = new Bouton("Épuisé", Style.SECONDAIRE);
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
            return new Pilule("Rupture", Theme.ROUGE);
        } else if (stock <= SEUIL_STOCK_FAIBLE) {
            return new Pilule("Plus que " + stock, Theme.ORANGE);
        }
        return new Pilule(stock + " en stock", Theme.VERT);
    }

    private void remplirGrille() {
        String filtre = recherche.getText().trim().toLowerCase(Locale.ROOT);
        composantsActifs.removeIf(c -> Boolean.TRUE.equals(c.getClientProperty("carte")));
        grille.removeAll();
        int affiches = 0;
        for (Produit p : catalogue) {
            if (filtre.isEmpty() || p.getNom().toLowerCase(Locale.ROOT).contains(filtre)) {
                if (affiches == 0) {
                    grille.setLayout(new GridLayout(0, colonnes, 18, 18));
                }
                grille.add(carteProduit(p));
                affiches++;
            }
        }
        if (affiches == 0) {
            grille.setLayout(new BorderLayout());
            JLabel vide = Theme.texte(catalogue.isEmpty()
                    ? "La boutique n'a encore aucun produit."
                    : "Aucun produit ne correspond à « " + recherche.getText().trim() + " ».",
                    14f, false, Theme.TEXTE_DOUX);
            vide.setHorizontalAlignment(SwingConstants.CENTER);
            vide.setBorder(new EmptyBorder(60, 0, 0, 0));
            grille.add(vide);
        }
        long dispo = catalogue.stream().filter(p -> p.getStock() > 0).count();
        sousTitreCatalogue.setText(catalogue.size() + " produit(s) en boutique, " + dispo + " disponible(s)");
        for (JLabel l : valeursDisponibles) {
            l.setText(String.valueOf(dispo));
        }
        grille.revalidate();
        grille.repaint();
    }

    // =====================================================================
    // Actions
    // =====================================================================

    private void afficher(String page) {
        navCatalogue.setActif(page.equals("catalogue"));
        navCommandes.setActif(page.equals("commandes"));
        pagesLayout.show(pages, page);
        rafraichir();
    }

    /** Recharge le catalogue ET mes commandes (une seule requête de chaque). */
    private void rafraichir() {
        executer(() -> new Object[]{reseau.lister(), reseau.mesCommandes()}, resultat -> {
            @SuppressWarnings("unchecked")
            List<Produit> produits = (List<Produit>) resultat[0];
            @SuppressWarnings("unchecked")
            List<Commande> commandes = (List<Commande>) resultat[1];
            catalogue.clear();
            catalogue.addAll(produits);
            catalogue.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
            remplirGrille();
            remplirCommandes(commandes);
            if (minuterieMessage == null || !minuterieMessage.isRunning()) {
                afficherMessage(produits.size() + " produit(s) et " + commandes.size()
                        + " commande(s) chargés.", null);
            }
        });
    }

    private void remplirCommandes(List<Commande> commandes) {
        Map<Integer, Produit> parId = new HashMap<>();
        for (Produit p : catalogue) {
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
            modeleCommandes.addRow(new Object[]{"#" + c.getId(), nom, unitaire, c.getQuantite(), sousTotal,
                    c.getStatut().getLibelle()});
            if (c.getStatut() == Commande.Statut.ANNULEE) {
                continue;   // une commande annulée ne compte pas dans les totaux
            }
            articles += c.getQuantite();
            if (p != null) {
                total += (long) p.getPrix() * c.getQuantite();
            }
        }
        for (JLabel l : valeursCommandes) {
            l.setText(String.valueOf(commandes.size()));
        }
        for (JLabel l : valeursDepense) {
            l.setText(prix(total));
        }
        valeurArticles.setText(String.valueOf(articles));
    }

    private void commander(Produit produit, int quantite) {
        executer(() -> reseau.commander(produit.getId(), quantite), idCommande -> {
            afficherMessage("Commande n°" + idCommande + " enregistrée : " + quantite + " × "
                    + produit.getNom() + " (" + prix((long) quantite * produit.getPrix()) + ")", Theme.VERT);
            quantitesChoisies.remove(produit.getId());
            rafraichir(); // le stock a changé
        });
    }

    private void seDeconnecter() {
        ecouteur.arreter();
        reseau.fermer();
        dispose();
        SwingUtilities.invokeLater(FenetreClient::ouvrirConnexion);
    }

    // =====================================================================
    // Mises à jour en direct (lignes EVT;... envoyées par le serveur)
    // =====================================================================

    /** Appelé dans le thread Swing pour chaque annonce du serveur. */
    private void surEvenement(String ligne) {
        String[] c = ligne.split(";", -1);
        try {
            switch (c[1]) {
                case "COMMANDE" -> {   // EVT;COMMANDE;idCommande;client;idProduit;quantite;stockRestant
                    int idProduit = Integer.parseInt(c[4]);
                    if (c[3].equals(nomClient)) {
                        return;   // notre propre commande : déjà affichée et actualisée
                    }
                    produitsModifies.add(idProduit);
                    afficherMessage(c[3] + " vient d'acheter " + c[5] + " × " + nomProduit(idProduit)
                            + " — il en reste " + c[6] + ".", Theme.ROSE);
                }
                case "AJOUT" -> {      // EVT;AJOUT;idProduit;nom;prix;stock
                    produitsModifies.add(Integer.parseInt(c[2]));
                    nomsConnus.put(Integer.parseInt(c[2]), c[3]);
                    afficherMessage("Nouveau produit en boutique : " + c[3] + " à "
                            + prix(Long.parseLong(c[4])) + ".", Theme.ROSE);
                }
                case "STOCK" -> {      // EVT;STOCK;idProduit;nouveauStock
                    int idProduit = Integer.parseInt(c[2]);
                    produitsModifies.add(idProduit);
                    afficherMessage("Stock mis à jour : " + nomProduit(idProduit) + " (" + c[3]
                            + " disponible(s)).", Theme.ROSE);
                }
                case "STATUT" -> {     // EVT;STATUT;idCommande;client;statut;idProduit;stock
                    Commande.Statut statut = Commande.Statut.valueOf(c[4]);
                    if (statut == Commande.Statut.ANNULEE) {
                        produitsModifies.add(Integer.parseInt(c[5]));
                    }
                    if (c[3].equals(nomClient)) {
                        afficherMessage("Votre commande n°" + c[2] + " est maintenant : "
                                + statut.getLibelle().toLowerCase() + ".", Theme.ROSE);
                    }
                }
                default -> {
                    return;
                }
            }
        } catch (RuntimeException e) {
            return;   // annonce mal formée : ignorée
        }
        planifierRafraichissement();
    }

    /** Recharge 300 ms après la dernière annonce (une seule fois pour une rafale). */
    private void planifierRafraichissement() {
        if (rafraichissement == null) {
            rafraichissement = new Timer(300, e -> {
                rafraichir();
                finEvidence.restart();
            });
            rafraichissement.setRepeats(false);
            finEvidence = new Timer(2500, e -> {
                produitsModifies.clear();
                remplirGrille();
            });
            finEvidence.setRepeats(false);
        }
        rafraichissement.restart();
    }

    private void surEtatDirect(boolean actif) {
        for (Pilule p : new Pilule[]{piluleDirect, piluleDirectMenu}) {
            p.setText(actif ? "● En direct" : "Direct coupé");
            p.setCouleur(actif ? Theme.VERT : Theme.ORANGE);
            p.setToolTipText(actif ? "Les changements de la boutique s'affichent automatiquement."
                    : "Mises à jour automatiques coupées : utilisez « Actualiser ».");
        }
    }

    private String nomProduit(int id) {
        for (Produit p : catalogue) {
            if (p.getId() == id) {
                return p.getNom();
            }
        }
        return nomsConnus.getOrDefault(id, "produit " + id);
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
            afficherMessage("Refusé par le serveur : " + cause.getMessage(), Theme.ROUGE);
            rafraichir();
        } else if (cause instanceof IOException) {
            afficherMessage("Connexion au serveur perdue (" + cause.getMessage() + ").", Theme.ROUGE);
            JOptionPane.showMessageDialog(this,
                    "Connexion au serveur perdue : " + cause.getMessage(),
                    "Erreur réseau", JOptionPane.ERROR_MESSAGE);
            for (JComponent c : composantsActifs) {
                c.setEnabled(false);
            }
            navCatalogue.setEnabled(false);
            navCommandes.setEnabled(false);
            composantsActifs.clear();
            ecouteur.arreter();
            surEtatDirect(false);
        } else {
            afficherMessage("Erreur inattendue : " + cause, Theme.ROUGE);
        }
    }

    private void activerBoutons(boolean actif) {
        for (JComponent c : composantsActifs) {
            c.setEnabled(actif);
        }
    }

    /** Message en bas de fenêtre ; en couleur (succès, erreur, direct) pendant 6 s. */
    private void afficherMessage(String texte, Color couleur) {
        message.setText(texte);
        message.setForeground(couleur == null ? Theme.TEXTE_DOUX : couleur);
        message.setIcon(new Puce(couleur == null ? Theme.TEXTE_PALE : couleur));
        if (minuterieMessage != null) {
            minuterieMessage.stop();
        }
        if (couleur != null) {
            minuterieMessage = new Timer(6000, e -> {
                message.setForeground(Theme.TEXTE_DOUX);
                message.setIcon(new Puce(Theme.TEXTE_PALE));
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

    private static Component aGauche(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    private static Bouton boutonMenu(String texte, int picto) {
        Bouton b = new Bouton(texte, Style.MENU) {
            @Override
            public void setActif(boolean a) {
                super.setActif(a);
                setIcon(new Pictogramme(picto, 18, a ? Theme.ROSE : Theme.TEXTE_DOUX));
            }
        };
        b.setIcon(new Pictogramme(picto, 18, Theme.TEXTE_DOUX));
        b.setBorder(new EmptyBorder(10, 14, 10, 14));
        return b;
    }

    private static JPanel carteStat(String libelle, JLabel valeur, Color couleur) {
        Carte carte = new Carte(new BorderLayout(0, 8), 20);
        carte.setBorder(new EmptyBorder(16, 20, 16, 20));
        JLabel nom = new Theme.Etiquette(libelle, new Puce(couleur), SwingConstants.LEFT);
        nom.setIconTextGap(8);
        nom.setForeground(Theme.TEXTE_DOUX);
        valeur.setForeground(Theme.TEXTE);
        valeur.setFont(valeur.getFont().deriveFont(Font.BOLD, 28f));
        carte.add(nom, BorderLayout.NORTH);
        carte.add(valeur, BorderLayout.CENTER);
        return carte;
    }

    private static void configurerTable(JTable table) {
        Theme.stylerTable(table);
        table.putClientProperty("colonnesDroite", 2);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.getTableHeader().setResizingAllowed(false);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc,
                                                           int ligne, int col) {
                super.getTableCellRendererComponent(t, v, false, false, ligne, col);
                setBorder(new EmptyBorder(0, 18, 0, 18));
                setBackground(ligne % 2 == 0 ? Theme.CARTE : new Color(0x1B171E));
                setForeground(col == 0 ? Theme.TEXTE_PALE : col == 4 ? Theme.ROSE : Theme.TEXTE);
                setFont(t.getFont().deriveFont(col == 1 || col == 4 ? Font.BOLD : Font.PLAIN));
                setHorizontalAlignment(col >= 2 ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return this;
            }
        });
        table.getColumnModel().getColumn(0).setPreferredWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(300);
    }

    // =====================================================================
    // Composants propres à la fenêtre client
    // =====================================================================

    /** Panneau qui prend toujours la largeur de la zone défilante (défilement vertical seulement). */
    private static class LargeurDeLaVue extends JPanel implements Scrollable {
        LargeurDeLaVue() {
            super(new BorderLayout());
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 40; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Sélecteur de quantité « − 1 + », borné entre 1 et le stock. */
    private static class Selecteur extends JPanel {
        private final JLabel affichage = new JLabel("1", SwingConstants.CENTER);
        private final Bouton moins = new Bouton("−", Style.DISCRET);
        private final Bouton plus = new Bouton("+", Style.DISCRET);
        private final int max;
        private final IntConsumer surChangement;
        private int n;

        Selecteur(int max, int initial, IntConsumer surChangement) {
            super(new BorderLayout());
            this.max = max;
            this.n = initial;
            this.surChangement = surChangement;
            setOpaque(false);
            setBorder(new EmptyBorder(1, 2, 1, 2));
            for (Bouton b : new Bouton[]{moins, plus}) {
                b.setBorder(new EmptyBorder(6, 12, 6, 12));
                b.setFont(b.getFont().deriveFont(Font.BOLD, 15f));
            }
            affichage.setPreferredSize(new Dimension(26, 0));
            affichage.setForeground(Theme.TEXTE);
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
            if (delta != 0) {
                surChangement.accept(n);
            }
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
            affichage.setForeground(actif ? Theme.TEXTE : Theme.TEXTE_PALE);
            changer(0);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.lisse(g);
            RoundRectangle2D f = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1.5f, getHeight() - 1.5f,
                    getHeight(), getHeight());
            g2.setColor(Theme.SURFACE);
            g2.fill(f);
            g2.setColor(Theme.BORDURE_FORTE);
            g2.draw(f);
            g2.dispose();
        }
    }

    /** Carré arrondi teinté avec l'initiale du produit. */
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
            Graphics2D g2 = Theme.lisse(g);
            g2.setColor(Theme.alpha(couleur, 34));
            g2.fill(new RoundRectangle2D.Float(0, 0, 46, 46, 14, 14));
            g2.setColor(Theme.alpha(couleur, 90));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, 45, 45, 14, 14));
            g2.setColor(couleur);
            g2.setFont(getFont().deriveFont(Font.BOLD, 20f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(lettre, (46 - fm.stringWidth(lettre)) / 2f, (46 - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    // =====================================================================
    // Connexion et lancement
    // =====================================================================

    /** Fenêtre de connexion : saisie du nom, puis CONNECTER;nom en arrière-plan. */
    private static void ouvrirConnexion() {
        JDialog d = new JDialog((Frame) null, "Connexion – Boutique", true);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        Theme.Fond fond = new Theme.Fond(new GridBagLayout());
        fond.setBorder(new EmptyBorder(36, 36, 36, 36));

        Carte carte = new Carte(null, 24);
        carte.setLayout(new BoxLayout(carte, BoxLayout.Y_AXIS));
        carte.setBorder(new EmptyBorder(30, 32, 30, 32));

        JLabel logo = new JLabel(new Pictogramme(Pictogramme.BOITE, 34, Theme.ROSE));
        JLabel titre = Theme.titreAccueil("Bienvenue dans la ", "boutique", 22f);
        JLabel sous = Theme.texte("Entrez votre nom pour commencer vos achats.", 13f, false, Theme.TEXTE_DOUX);
        JLabel etiquette = Theme.texte("Nom", 12f, true, Theme.TEXTE_DOUX);

        Theme.ChampIndice champ = new Theme.ChampIndice("ex. amine", 20);
        JPanel enveloppe = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = Theme.lisse(g);
                RoundRectangle2D f = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1.5f,
                        getHeight() - 1.5f, 14, 14);
                g2.setColor(Theme.SURFACE);
                g2.fill(f);
                g2.setColor(champ.hasFocus() ? Theme.ROSE_FONCE : Theme.BORDURE_FORTE);
                g2.draw(f);
                g2.dispose();
            }
        };
        enveloppe.setOpaque(false);
        enveloppe.setBorder(new EmptyBorder(10, 14, 10, 14));
        champ.setBorder(null);
        champ.setOpaque(false);
        enveloppe.add(champ);
        enveloppe.setPreferredSize(new Dimension(340, 44));
        enveloppe.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        champ.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { enveloppe.repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { enveloppe.repaint(); }
        });

        JLabel erreur = Theme.texte(" ", 12f, false, Theme.ROUGE);
        Bouton entrer = new Bouton("Se connecter", Style.PRINCIPAL);
        entrer.setIcon(new Pictogramme(Pictogramme.ENTREE, 16, Theme.ROSE_TEXTE));
        entrer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        entrer.setHorizontalAlignment(SwingConstants.CENTER);

        for (JComponent c : new JComponent[]{logo, titre, sous, etiquette, enveloppe, erreur, entrer}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
        }
        carte.add(logo);
        carte.add(Box.createVerticalStrut(16));
        carte.add(titre);
        carte.add(Box.createVerticalStrut(6));
        carte.add(sous);
        carte.add(Box.createVerticalStrut(24));
        carte.add(etiquette);
        carte.add(Box.createVerticalStrut(8));
        carte.add(enveloppe);
        carte.add(Box.createVerticalStrut(8));
        carte.add(erreur);
        carte.add(Box.createVerticalStrut(12));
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
                        new FenetreClient(reseau, nom).setVisible(true);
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
