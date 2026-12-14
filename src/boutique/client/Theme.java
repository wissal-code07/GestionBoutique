package boutique.client;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Charte graphique commune aux deux fenêtres (client et admin) : thème sombre prune,
 * cartes arrondies, accent rose, boutons en pilule.
 * Ne contient que de l'affichage : aucune logique réseau ni métier.
 */
public final class Theme {

    private Theme() {
    }

    // ----- couleurs -----
    public static final Color FOND_HAUT = new Color(0x0C0A0E);
    public static final Color FOND_BAS = new Color(0x1C1220);
    public static final Color HALO = new Color(0x5A2D52);
    public static final Color PANNEAU = new Color(0x131015);
    public static final Color CARTE = new Color(0x17131A);
    public static final Color CARTE_HAUT = new Color(0x1F1922);
    public static final Color SURFACE = new Color(0x231D27);      // champs, boutons secondaires
    public static final Color SURFACE_SURVOL = new Color(0x2E2633);
    public static final Color BORDURE = new Color(0x2C2531);
    public static final Color BORDURE_FORTE = new Color(0x40364A);
    public static final Color TEXTE = new Color(0xF5F0F6);
    public static final Color TEXTE_DOUX = new Color(0xA79DAD);
    public static final Color TEXTE_PALE = new Color(0x6F6576);
    public static final Color ROSE = new Color(0xE7A6CC);
    public static final Color ROSE_FONCE = new Color(0xB8669A);
    public static final Color ROSE_TEXTE = new Color(0x2A0E22);  // texte sur bouton rose
    public static final Color MAUVE = new Color(0x4E2B47);
    public static final Color MAUVE_CLAIR = new Color(0x7A4570);
    public static final Color VERT = new Color(0x4ADE80);
    public static final Color ROUGE = new Color(0xF87171);
    public static final Color ORANGE = new Color(0xFBBF24);
    public static final Color BLEU = new Color(0x7DB4FF);
    public static final Color VIOLET = new Color(0xC79BFF);
    public static final Color[] TEINTES = {ROSE, BLEU, VIOLET, VERT, ORANGE, new Color(0x5EEAD4)};

    // ----------------------------------------------------------------- installation

    /** Apparence de base (à appeler avant de créer les composants). */
    public static void installer() {
        try {
            // l'apparence multiplateforme respecte les couleurs ci-dessous sur Windows, Linux et macOS
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            // on garde l'apparence par défaut
        }
        String famille = "Dialog";
        List<String> installees = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String candidate : new String[]{"Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue",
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
                UIManager.put(cle, new FontUIResource(famille, Font.PLAIN, Math.max(13, f.getSize())));
            }
        }
        ColorUIResource fond = new ColorUIResource(CARTE);
        ColorUIResource texte = new ColorUIResource(TEXTE);
        ColorUIResource surface = new ColorUIResource(SURFACE);
        for (String cle : new String[]{"Panel.background", "OptionPane.background", "Viewport.background",
                "ScrollPane.background", "RootPane.background", "Table.background", "control"}) {
            UIManager.put(cle, fond);
        }
        for (String cle : new String[]{"Label.foreground", "OptionPane.messageForeground", "Table.foreground",
                "TextField.foreground", "FormattedTextField.foreground", "TextField.caretForeground",
                "FormattedTextField.caretForeground", "Button.foreground", "ToolTip.foreground",
                "CheckBox.foreground", "TextField.selectionForeground", "FormattedTextField.selectionForeground"}) {
            UIManager.put(cle, texte);
        }
        for (String cle : new String[]{"TextField.background", "FormattedTextField.background",
                "TextField.inactiveBackground", "FormattedTextField.inactiveBackground", "Spinner.background",
                "Button.background", "ToolTip.background"}) {
            UIManager.put(cle, surface);
        }
        UIManager.put("TextField.inactiveForeground", new ColorUIResource(TEXTE_DOUX));
        UIManager.put("FormattedTextField.inactiveForeground", new ColorUIResource(TEXTE_DOUX));
        UIManager.put("Label.disabledForeground", new ColorUIResource(TEXTE_PALE));
        UIManager.put("TextField.selectionBackground", new ColorUIResource(MAUVE_CLAIR));
        UIManager.put("FormattedTextField.selectionBackground", new ColorUIResource(MAUVE_CLAIR));
        UIManager.put("Button.select", new ColorUIResource(SURFACE_SURVOL));
        UIManager.put("Button.disabledText", new ColorUIResource(TEXTE_PALE));
        UIManager.put("Button.focus", new ColorUIResource(SURFACE));
        // boutons des fenêtres de confirmation (JOptionPane) : dégradé sombre au lieu du gris clair
        UIManager.put("Button.gradient", Arrays.asList(0.3f, 0f, SURFACE_SURVOL, SURFACE, SURFACE));
        UIManager.put("OptionPane.questionIcon", new IconeDialogue('?', ROSE));
        UIManager.put("OptionPane.yesButtonText", "Oui");
        UIManager.put("OptionPane.noButtonText", "Non");
        UIManager.put("OptionPane.cancelButtonText", "Annuler");
        UIManager.put("OptionPane.okButtonText", "OK");
        UIManager.put("OptionPane.informationIcon", new IconeDialogue('i', BLEU));
        UIManager.put("OptionPane.warningIcon", new IconeDialogue('!', ORANGE));
        UIManager.put("OptionPane.errorIcon", new IconeDialogue('×', ROUGE));
        UIManager.put("Button.border", BorderFactory.createCompoundBorder(
                new Arrondi(BORDURE_FORTE, 12), new EmptyBorder(6, 16, 6, 16)));
        UIManager.put("TextField.border", BorderFactory.createCompoundBorder(
                new Arrondi(BORDURE_FORTE, 10), new EmptyBorder(6, 10, 6, 10)));
        UIManager.put("FormattedTextField.border", new EmptyBorder(6, 10, 6, 6));
        UIManager.put("Spinner.border", new Arrondi(BORDURE_FORTE, 10));
        UIManager.put("Spinner.arrowButtonBorder", new EmptyBorder(0, 0, 0, 0));
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                new Arrondi(BORDURE_FORTE, 8), new EmptyBorder(4, 8, 4, 8)));
        UIManager.put("ScrollBar.width", 10);
    }

    // ----------------------------------------------------------------- aides de dessin

    public static Graphics2D lisse(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g2;
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    public static JLabel texte(String s, float taille, boolean gras, Color couleur) {
        JLabel l = new Etiquette(s);
        l.setFont(l.getFont().deriveFont(gras ? Font.BOLD : Font.PLAIN, taille));
        l.setForeground(couleur);
        return l;
    }

    /**
     * JLabel avec une petite marge en largeur. Sous Windows avec un zoom d'écran à 125 % ou 150 %,
     * Java dessine parfois le texte un peu plus large que la taille calculée, ce qui le coupe
     * en « … » dans les mises en page qui utilisent la taille préférée.
     */
    public static class Etiquette extends JLabel {
        public Etiquette(String s) {
            super(s);
        }

        public Etiquette(String s, Icon icone, int alignement) {
            super(s, icone, alignement);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            if (!isPreferredSizeSet()) {
                d.width += marge(this);
            }
            return d;
        }
    }

    static int marge(JComponent c) {
        return (int) Math.ceil(c.getFont().getSize2D() * 0.4f) + 4;
    }

    /** « Bienvenue, <rose>nom</rose> » comme sur la maquette. */
    public static JLabel titreAccueil(String debut, String nom, float taille) {
        String hex = String.format("#%06X", ROSE.getRGB() & 0xFFFFFF);
        JLabel l = new JLabel("<html>" + debut + "<span style='color:" + hex + "'>" + echapper(nom) + "</span></html>");
        l.setFont(l.getFont().deriveFont(Font.BOLD, taille));
        l.setForeground(TEXTE);
        return l;
    }

    private static String echapper(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ----------------------------------------------------------------- composants

    /** Fond de fenêtre : dégradé noir vers prune, avec un halo en haut à droite. */
    public static class Fond extends JPanel {
        public Fond(LayoutManager layout) {
            super(layout);
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            int w = getWidth();
            int h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, FOND_HAUT, w * 0.4f, h, FOND_BAS));
            g2.fillRect(0, 0, w, h);
            float r = Math.max(w, h) * 0.55f;
            g2.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.85f, h * 0.05f), r,
                    new float[]{0f, 1f}, new Color[]{alpha(HALO, 90), alpha(HALO, 0)}));
            g2.fillRect(0, 0, w, h);
            g2.dispose();
        }
    }

    /** Carte arrondie : fond sombre en léger dégradé, bordure fine. */
    public static class Carte extends JPanel {
        private final int rayon;
        public boolean evidence;   // bordure rose (élément modifié à l'instant)
        public Color fondHaut = CARTE_HAUT;
        public Color fondBas = CARTE;

        public Carte() {
            this(new BorderLayout(), 18);
        }

        public Carte(LayoutManager layout, int rayon) {
            super(layout);
            this.rayon = rayon;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D forme = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1.5f, h - 1.5f, rayon, rayon);
            g2.setPaint(new GradientPaint(0, 0, fondHaut, 0, h, fondBas));
            g2.fill(forme);
            if (evidence) {
                g2.setColor(ROSE);
                g2.setStroke(new BasicStroke(2f));
            } else {
                g2.setColor(BORDURE);
            }
            g2.draw(forme);
            g2.dispose();
        }
    }

    /** Bordure arrondie fine. */
    public static class Arrondi extends AbstractBorder {
        private final Color couleur;
        private final int rayon;

        public Arrondi(Color couleur, int rayon) {
            this.couleur = couleur;
            this.rayon = rayon;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = lisse(g);
            g2.setColor(couleur);
            g2.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w - 1.5f, h - 1.5f, rayon, rayon));
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(2, 2, 2, 2);
        }
    }

    /** Les styles de bouton de la maquette. */
    public enum Style {
        PRINCIPAL,   // pilule rose en dégradé
        SECONDAIRE,  // pilule sombre avec bordure
        MENU,        // ligne du menu latéral (mauve quand active)
        DANGER,      // contour rouge discret
        DISCRET      // sans fond (petits boutons + / −)
    }

    /** Bouton dessiné à la main : même rendu sur tous les systèmes. */
    public static class Bouton extends JButton {
        private Style style;
        private boolean actif;   // pour MENU : page affichée

        public Bouton(String texte, Style style) {
            super(texte);
            this.style = style;
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setIconTextGap(9);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(9, 18, 9, 18));
            appliquerCouleurTexte();
            if (style == Style.PRINCIPAL) {
                setFont(getFont().deriveFont(Font.BOLD));
            }
        }

        public void setStyle(Style s) {
            style = s;
            appliquerCouleurTexte();
            repaint();
        }

        public void setActif(boolean a) {
            actif = a;
            setFont(getFont().deriveFont(a ? Font.BOLD : Font.PLAIN));
            appliquerCouleurTexte();
            repaint();
        }

        private void appliquerCouleurTexte() {
            switch (style) {
                case PRINCIPAL -> setForeground(ROSE_TEXTE);
                case DANGER -> setForeground(ROUGE);
                case MENU -> setForeground(actif ? TEXTE : TEXTE_DOUX);
                default -> setForeground(TEXTE);
            }
        }

        @Override
        public void setEnabled(boolean b) {
            super.setEnabled(b);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            int w = getWidth();
            int h = getHeight();
            boolean survol = isEnabled() && (getModel().isRollover() || getModel().isPressed());
            float rayon = style == Style.MENU ? 14 : h;   // pilule
            RoundRectangle2D forme = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1.5f, h - 1.5f, rayon, rayon);
            switch (style) {
                case PRINCIPAL -> {
                    if (isEnabled()) {
                        Color a = survol ? ROSE : ROSE_FONCE;
                        g2.setPaint(new GradientPaint(0, 0, a, w, h, survol ? new Color(0xF6C9E2) : ROSE));
                    } else {
                        g2.setColor(SURFACE);
                    }
                    g2.fill(forme);
                }
                case SECONDAIRE, DANGER -> {
                    g2.setColor(survol ? SURFACE_SURVOL : SURFACE);
                    g2.fill(forme);
                    g2.setColor(style == Style.DANGER ? alpha(ROUGE, 110) : BORDURE_FORTE);
                    g2.draw(forme);
                }
                case MENU -> {
                    if (actif) {
                        g2.setPaint(new GradientPaint(0, 0, MAUVE_CLAIR, w, 0, MAUVE));
                        g2.fill(forme);
                        g2.setColor(alpha(ROSE, 70));
                        g2.draw(forme);
                    } else if (survol) {
                        g2.setColor(SURFACE);
                        g2.fill(forme);
                    }
                }
                case DISCRET -> {
                    if (survol) {
                        g2.setColor(SURFACE_SURVOL);
                        g2.fill(forme);
                    }
                }
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Champ texte avec un texte d'aide grisé tant qu'il est vide. */
    public static class ChampIndice extends JTextField {
        private final String indice;

        public ChampIndice(String indice, int colonnes) {
            super(colonnes);
            this.indice = indice;
            setForeground(TEXTE);
            setCaretColor(TEXTE);
            setSelectionColor(MAUVE_CLAIR);
            setSelectedTextColor(TEXTE);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty()) {
                Graphics2D g2 = lisse(g);
                g2.setColor(TEXTE_PALE);
                g2.setFont(getFont());
                Insets i = getInsets();
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(indice, i.left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    /** Champ de recherche en pilule avec une loupe ; contour rose quand il a le focus. */
    public static JPanel enveloppeRecherche(JTextField champ, int largeur) {
        JPanel p = new JPanel(new BorderLayout(8, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = lisse(g);
                RoundRectangle2D f = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1.5f,
                        getHeight() - 1.5f, getHeight(), getHeight());
                g2.setColor(SURFACE);
                g2.fill(f);
                g2.setColor(champ.hasFocus() ? ROSE_FONCE : BORDURE_FORTE);
                g2.draw(f);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(7, 16, 7, 16));
        p.setPreferredSize(new Dimension(largeur, 38));
        p.add(new JLabel(new Pictogramme(Pictogramme.LOUPE, 16, TEXTE_DOUX)), BorderLayout.WEST);
        champ.setBorder(null);
        champ.setOpaque(false);
        champ.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { p.repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { p.repaint(); }
        });
        p.add(champ, BorderLayout.CENTER);
        return p;
    }

    /** Étiquette en pilule colorée (état du stock, « En direct »…). */
    public static class Pilule extends Etiquette {
        private Color couleur;

        public Pilule(String texte, Color couleur) {
            super(texte);
            setFont(getFont().deriveFont(Font.BOLD, 12f));
            setBorder(new EmptyBorder(4, 11, 4, 11));
            setHorizontalAlignment(SwingConstants.CENTER);
            setCouleur(couleur);
        }

        public void setCouleur(Color c) {
            couleur = c;
            setForeground(c);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            g2.setColor(alpha(couleur, 34));
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Petit point de couleur (icône). */
    public static class Puce implements Icon {
        private final Color couleur;

        public Puce(Color couleur) {
            this.couleur = couleur;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = lisse(g);
            g2.setColor(alpha(couleur, 60));
            g2.fill(new Ellipse2D.Float(x, y, 10, 10));
            g2.setColor(couleur);
            g2.fill(new Ellipse2D.Float(x + 2, y + 2, 6, 6));
            g2.dispose();
        }

        @Override public int getIconWidth() { return 10; }
        @Override public int getIconHeight() { return 10; }
    }

    /** Icône ronde des fenêtres de message (?, i, !, ×). */
    public static class IconeDialogue implements Icon {
        private final String signe;
        private final Color couleur;

        public IconeDialogue(char signe, Color couleur) {
            this.signe = String.valueOf(signe);
            this.couleur = couleur;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = lisse(g);
            g2.setColor(alpha(couleur, 40));
            g2.fill(new Ellipse2D.Float(x, y, 36, 36));
            g2.setColor(couleur);
            g2.setFont(new Font("Dialog", Font.BOLD, 18));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(signe, x + (36 - fm.stringWidth(signe)) / 2f, y + (36 - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }

        @Override public int getIconWidth() { return 36; }
        @Override public int getIconHeight() { return 36; }
    }

    /** Rond avec une initiale (avatar). */
    public static class Avatar extends JComponent {
        private final String lettre;
        private final int taille;

        public Avatar(String nom, int taille) {
            this.lettre = nom == null || nom.isEmpty() ? "?" : nom.substring(0, 1).toUpperCase(Locale.FRANCE);
            this.taille = taille;
            setPreferredSize(new Dimension(taille, taille));
            setMinimumSize(new Dimension(taille, taille));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            float y = (getHeight() - taille) / 2f;
            g2.setPaint(new GradientPaint(0, y, ROSE, taille, y + taille, MAUVE_CLAIR));
            g2.fill(new Ellipse2D.Float(0, y, taille, taille));
            g2.setColor(ROSE_TEXTE);
            g2.setFont(getFont().deriveFont(Font.BOLD, taille * 0.42f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(lettre, (taille - fm.stringWidth(lettre)) / 2f,
                    y + (taille - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    /** Barre de défilement fine et sombre. */
    public static class Defilement extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = BORDURE_FORTE;
            trackColor = new Color(0, 0, 0, 0);
        }

        @Override
        protected JButton createDecreaseButton(int o) {
            return boutonVide();
        }

        @Override
        protected JButton createIncreaseButton(int o) {
            return boutonVide();
        }

        private static JButton boutonVide() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            // piste invisible
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty()) {
                return;
            }
            Graphics2D g2 = lisse(g);
            g2.setColor(isThumbRollover() ? TEXTE_PALE : BORDURE_FORTE);
            g2.fill(new RoundRectangle2D.Float(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8));
            g2.dispose();
        }
    }

    /** Zone défilante sombre et arrondie (pour les tableaux et listes). */
    public static JScrollPane defilant(Component contenu, boolean bordure) {
        JScrollPane sp = new JScrollPane(contenu);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(!(contenu instanceof JTable) ? false : true);
        sp.getViewport().setBackground(CARTE);
        sp.setBorder(bordure ? new Arrondi(BORDURE, 16) : BorderFactory.createEmptyBorder());
        sp.setViewportBorder(null);
        sp.getVerticalScrollBar().setUI(new Defilement());
        sp.getHorizontalScrollBar().setUI(new Defilement());
        sp.getVerticalScrollBar().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        JPanel coin = new JPanel();
        coin.setBackground(CARTE);
        sp.setCorner(ScrollPaneConstants.UPPER_RIGHT_CORNER, coin);
        return sp;
    }

    /** En-tête de tableau : fond sombre, libellés en petites capitales grisées. */
    public static void stylerEntete(JTable table) {
        JTableHeader entete = table.getTableHeader();
        entete.setReorderingAllowed(false);
        entete.setPreferredSize(new Dimension(0, 42));
        entete.setBackground(CARTE_HAUT);
        entete.setBorder(null);
        entete.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc,
                                                           int ligne, int col) {
                super.getTableCellRendererComponent(t, v, false, false, ligne, col);
                setOpaque(true);
                setBackground(CARTE_HAUT);
                setForeground(TEXTE_PALE);
                setFont(t.getFont().deriveFont(Font.BOLD, 11.5f));
                setText(String.valueOf(v).toUpperCase(Locale.FRANCE));
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, BORDURE),
                        new EmptyBorder(0, 18, 0, 18)));
                Class<?> type = t.getColumnClass(col);
                boolean droite = Integer.class.equals(type) || Number.class.isAssignableFrom(type)
                        || (t.getClientProperty("colonnesDroite") instanceof Integer
                        && col >= (Integer) t.getClientProperty("colonnesDroite"));
                setHorizontalAlignment(droite ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return this;
            }
        });
    }

    /** Réglages communs des tableaux sombres. */
    public static void stylerTable(JTable table) {
        table.setBackground(CARTE);
        table.setForeground(TEXTE);
        table.setRowHeight(44);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(0x231D27));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(new Color(0x3A2537));
        table.setSelectionForeground(TEXTE);
        stylerEntete(table);
    }

    // ----------------------------------------------------------------- pictogrammes

    /** Pictogrammes vectoriels communs (pas d'images à fournir). */
    public static class Pictogramme implements Icon {
        public static final int GRILLE = 0, DOCUMENT = 1, PANIER = 2, ACTUALISER = 3, LOUPE = 4, SORTIE = 5,
                ACCUEIL = 6, BOITE = 7, PLUS = 8, CRAYON = 9, ENTREE = 10, VALIDER = 11, CROIX = 12,
                SIGNAL = 13, ETINCELLE = 14;
        private final int type;
        private final int taille;
        private final Color couleur;

        public Pictogramme(int type, int taille, Color couleur) {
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
            g2.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            java.awt.geom.Path2D p = new java.awt.geom.Path2D.Float();
            switch (type) {
                case GRILLE -> {
                    g2.draw(new RoundRectangle2D.Float(3, 3, 7, 7, 2.5f, 2.5f));
                    g2.draw(new RoundRectangle2D.Float(14, 3, 7, 7, 2.5f, 2.5f));
                    g2.draw(new RoundRectangle2D.Float(3, 14, 7, 7, 2.5f, 2.5f));
                    g2.draw(new RoundRectangle2D.Float(14, 14, 7, 7, 2.5f, 2.5f));
                }
                case DOCUMENT -> {
                    g2.draw(new RoundRectangle2D.Float(5, 2.5f, 14, 19, 3, 3));
                    g2.drawLine(9, 8, 15, 8);
                    g2.drawLine(9, 12, 15, 12);
                    g2.drawLine(9, 16, 13, 16);
                }
                case PANIER -> {
                    p.moveTo(2, 3);
                    p.lineTo(5, 3);
                    p.lineTo(7.5, 15);
                    p.lineTo(19, 15);
                    p.lineTo(21, 7);
                    p.lineTo(6, 7);
                    g2.draw(p);
                    g2.fill(new Ellipse2D.Float(7.5f, 18, 3, 3));
                    g2.fill(new Ellipse2D.Float(16, 18, 3, 3));
                }
                case ACTUALISER -> {
                    g2.draw(new java.awt.geom.Arc2D.Float(4, 4, 16, 16, 60, 290, java.awt.geom.Arc2D.OPEN));
                    p.moveTo(15, 2.5);
                    p.lineTo(17.5, 5.5);
                    p.lineTo(14, 7.5);
                    g2.draw(p);
                }
                case LOUPE -> {
                    g2.draw(new Ellipse2D.Float(3, 3, 13, 13));
                    g2.drawLine(15, 15, 21, 21);
                }
                case SORTIE -> {
                    p.moveTo(10, 3);
                    p.lineTo(4, 3);
                    p.lineTo(4, 21);
                    p.lineTo(10, 21);
                    p.moveTo(9, 12);
                    p.lineTo(21, 12);
                    p.moveTo(17, 8);
                    p.lineTo(21, 12);
                    p.lineTo(17, 16);
                    g2.draw(p);
                }
                case ENTREE -> {
                    p.moveTo(14, 3);
                    p.lineTo(20, 3);
                    p.lineTo(20, 21);
                    p.lineTo(14, 21);
                    p.moveTo(3, 12);
                    p.lineTo(15, 12);
                    p.moveTo(11, 8);
                    p.lineTo(15, 12);
                    p.lineTo(11, 16);
                    g2.draw(p);
                }
                case ACCUEIL -> {
                    p.moveTo(3, 11);
                    p.lineTo(12, 3.5);
                    p.lineTo(21, 11);
                    p.moveTo(5.5, 9.5);
                    p.lineTo(5.5, 20.5);
                    p.lineTo(18.5, 20.5);
                    p.lineTo(18.5, 9.5);
                    g2.draw(p);
                    g2.draw(new RoundRectangle2D.Float(10, 14, 4, 6.5f, 1, 1));
                }
                case BOITE -> {
                    p.moveTo(12, 2.5);
                    p.lineTo(20.5, 7);
                    p.lineTo(20.5, 17);
                    p.lineTo(12, 21.5);
                    p.lineTo(3.5, 17);
                    p.lineTo(3.5, 7);
                    p.closePath();
                    p.moveTo(3.5, 7);
                    p.lineTo(12, 11.5);
                    p.lineTo(20.5, 7);
                    p.moveTo(12, 11.5);
                    p.lineTo(12, 21.5);
                    g2.draw(p);
                }
                case PLUS -> {
                    g2.drawLine(12, 5, 12, 19);
                    g2.drawLine(5, 12, 19, 12);
                }
                case CRAYON -> {
                    p.moveTo(4, 20);
                    p.lineTo(5, 15.5);
                    p.lineTo(16, 4.5);
                    p.lineTo(19.5, 8);
                    p.lineTo(8.5, 19);
                    p.closePath();
                    p.moveTo(13.5, 7);
                    p.lineTo(17, 10.5);
                    g2.draw(p);
                }
                case VALIDER -> {
                    p.moveTo(5, 12.5);
                    p.lineTo(10, 17.5);
                    p.lineTo(19.5, 7);
                    g2.draw(p);
                }
                case CROIX -> {
                    g2.drawLine(6, 6, 18, 18);
                    g2.drawLine(18, 6, 6, 18);
                }
                case SIGNAL -> {
                    g2.fill(new Ellipse2D.Float(10, 10, 4, 4));
                    g2.draw(new java.awt.geom.Arc2D.Float(6, 6, 12, 12, -50, 100, java.awt.geom.Arc2D.OPEN));
                    g2.draw(new java.awt.geom.Arc2D.Float(6, 6, 12, 12, 130, 100, java.awt.geom.Arc2D.OPEN));
                    g2.draw(new java.awt.geom.Arc2D.Float(2, 2, 20, 20, -50, 100, java.awt.geom.Arc2D.OPEN));
                    g2.draw(new java.awt.geom.Arc2D.Float(2, 2, 20, 20, 130, 100, java.awt.geom.Arc2D.OPEN));
                }
                case ETINCELLE -> {
                    p.moveTo(12, 2.5);
                    p.curveTo(12.8, 8.5, 15.5, 11.2, 21.5, 12);
                    p.curveTo(15.5, 12.8, 12.8, 15.5, 12, 21.5);
                    p.curveTo(11.2, 15.5, 8.5, 12.8, 2.5, 12);
                    p.curveTo(8.5, 11.2, 11.2, 8.5, 12, 2.5);
                    p.closePath();
                    g2.fill(p);
                }
                default -> {
                }
            }
            g2.dispose();
        }
    }

    // ----------------------------------------------------------------- graphique

    /** Graphique en barres arrondies (ex. stock par produit), avec une ligne de seuil en pointillés. */
    public static class Barres extends JComponent {
        private List<String> noms = new java.util.ArrayList<>();
        private List<Integer> valeurs = new java.util.ArrayList<>();
        private int seuil = -1;
        private String libelleSeuil = "";
        private int survole = -1;

        public Barres() {
            setOpaque(false);
            setPreferredSize(new Dimension(600, 220));
            addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                @Override
                public void mouseMoved(java.awt.event.MouseEvent e) {
                    int i = indexSous(e.getX());
                    if (i != survole) {
                        survole = i;
                        repaint();
                    }
                }
            });
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    survole = -1;
                    repaint();
                }
            });
        }

        public void setDonnees(List<String> noms, List<Integer> valeurs, int seuil, String libelleSeuil) {
            this.noms = noms;
            this.valeurs = valeurs;
            this.seuil = seuil;
            this.libelleSeuil = libelleSeuil;
            survole = -1;
            repaint();
        }

        private static final int GAUCHE = 44, DROITE = 16, HAUT = 26, BAS = 34;

        private int indexSous(int x) {
            int n = valeurs.size();
            if (n == 0) {
                return -1;
            }
            float pas = (getWidth() - GAUCHE - DROITE) / (float) n;
            int i = (int) ((x - GAUCHE) / pas);
            return i >= 0 && i < n ? i : -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            int w = getWidth();
            int h = getHeight();
            int n = valeurs.size();
            g2.setFont(getFont().deriveFont(11.5f));
            FontMetrics fm = g2.getFontMetrics();
            if (n == 0) {
                g2.setColor(TEXTE_PALE);
                String vide = "Aucun produit pour l'instant";
                g2.drawString(vide, (w - fm.stringWidth(vide)) / 2, h / 2);
                g2.dispose();
                return;
            }
            int max = Math.max(1, Math.max(seuil, valeurs.stream().mapToInt(Integer::intValue).max().orElse(1)));
            int graduation = graduation(max);
            int sommet = ((max + graduation - 1) / graduation) * graduation;
            int zoneH = h - HAUT - BAS;
            int zoneW = w - GAUCHE - DROITE;

            // grille horizontale
            float[] pointilles = {3f, 5f};
            for (int v = 0; v <= sommet; v += graduation) {
                int y = HAUT + zoneH - Math.round(zoneH * v / (float) sommet);
                g2.setColor(BORDURE);
                g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, pointilles, 0f));
                g2.drawLine(GAUCHE, y, w - DROITE, y);
                g2.setColor(TEXTE_PALE);
                String t = String.valueOf(v);
                g2.drawString(t, GAUCHE - 10 - fm.stringWidth(t), y + fm.getAscent() / 2 - 1);
            }

            // barres
            float pas = zoneW / (float) n;
            float largeur = Math.min(46f, pas * 0.56f);
            for (int i = 0; i < n; i++) {
                int v = valeurs.get(i);
                float x = GAUCHE + pas * i + (pas - largeur) / 2f;
                float hb = Math.max(v == 0 ? 0 : 4, zoneH * v / (float) sommet);
                float y = HAUT + zoneH - hb;
                boolean faible = seuil >= 0 && v <= seuil;
                Color haut = faible ? ORANGE : ROSE;
                Color bas = faible ? alpha(ORANGE, 60) : alpha(MAUVE_CLAIR, 120);
                if (survole >= 0 && survole != i) {
                    haut = alpha(haut, 120);
                    bas = alpha(bas, 50);
                }
                if (hb > 0) {
                    g2.setPaint(new GradientPaint(0, y, haut, 0, y + hb, bas));
                    // coins arrondis en haut seulement : la barre part bien de l'axe
                    java.awt.geom.Area barre = new java.awt.geom.Area(
                            new RoundRectangle2D.Float(x, y, largeur, hb, 10, 10));
                    if (hb > 10) {
                        barre.add(new java.awt.geom.Area(
                                new java.awt.geom.Rectangle2D.Float(x, y + hb / 2f, largeur, hb / 2f)));
                    }
                    g2.fill(barre);
                }
                // valeur au-dessus de la barre
                g2.setColor(survole == i ? TEXTE : TEXTE_DOUX);
                g2.setFont(getFont().deriveFont(Font.BOLD, 11.5f));
                String t = String.valueOf(v);
                g2.drawString(t, x + (largeur - g2.getFontMetrics().stringWidth(t)) / 2f, y - 6);
                // nom sous la barre
                g2.setFont(getFont().deriveFont(11.5f));
                String nom = couper(noms.get(i), g2.getFontMetrics(), (int) pas - 6);
                g2.setColor(survole == i ? TEXTE : TEXTE_PALE);
                g2.drawString(nom, GAUCHE + pas * i + (pas - g2.getFontMetrics().stringWidth(nom)) / 2f,
                        h - BAS + 20);
            }
            // seuil
            if (seuil >= 0 && seuil <= sommet) {
                int y = HAUT + zoneH - Math.round(zoneH * seuil / (float) sommet);
                g2.setColor(alpha(ORANGE, 170));
                g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
                        new float[]{6f, 5f}, 0f));
                g2.drawLine(GAUCHE, y, w - DROITE, y);
                g2.setFont(getFont().deriveFont(Font.BOLD, 11f));
                g2.drawString(libelleSeuil, w - DROITE - g2.getFontMetrics().stringWidth(libelleSeuil), y - 6);
            }
            g2.dispose();
        }

        private static int graduation(int max) {
            int[] pas = {1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500, 1000, 2000, 5000, 10000};
            for (int p : pas) {
                if (max / p <= 5) {
                    return p;
                }
            }
            return Math.max(1, max / 5);
        }

        private static String couper(String s, FontMetrics fm, int largeur) {
            if (fm.stringWidth(s) <= largeur) {
                return s;
            }
            while (s.length() > 1 && fm.stringWidth(s + "…") > largeur) {
                s = s.substring(0, s.length() - 1);
            }
            return s + "…";
        }
    }
}
