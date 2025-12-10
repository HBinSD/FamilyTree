import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.geom.Point2D;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.List;

public class FamilyTreeApp extends JFrame {
    private static final String DB_URL = "jdbc:sqlserver://localhost:1433;databaseName=CayPhaHe;encrypt=false";
    private static final String DB_USER = "sa";
    private static final String DB_PASS = "123456";

    private DBHelper db;
    private FamilyTreePanel treePanel;
    private JList<Person> listPeople;
    private DefaultListModel<Person> listModel;

    public FamilyTreeApp() {
        super("Cây Phả Hệ");
        db = new DBHelper(DB_URL, DB_USER, DB_PASS);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1600, 800);
        setLocationRelativeTo(null);
        initUI();
        loadData();
        
    }

    private boolean isRoot(Person p, Map<Integer, Person> map) {
        // Nếu có parent → không phải root
        if (p.parentId != null) return false;

        // Nếu spouse có parent → cũng KHÔNG phải root
        if (p.spouseId != null && map.containsKey(p.spouseId)) {    
            Person sp = map.get(p.spouseId);
            if (sp != null && sp.parentId != null) return false;
        }

        return true;
    }


    private void initUI() {
        JPanel main = new JPanel(new BorderLayout(8,8));
        main.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        setContentPane(main);

        // Title
        JLabel title = new JLabel("CÂY PHẢ HỆ", SwingConstants.CENTER);
        title.setFont(new Font("Arial", Font.BOLD, 22));
        main.add(title, BorderLayout.NORTH);

        // Left
        JPanel left = new JPanel(new BorderLayout(6,6));
        left.setPreferredSize(new Dimension(400, 0));
        listModel = new DefaultListModel<>();
        listPeople = new JList<>(listModel);
        listPeople.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        left.add(new JScrollPane(listPeople), BorderLayout.CENTER);

        JPanel btns = new JPanel(new GridLayout(1,3,6,6));
        JButton btnAdd = new JButton("Thêm");
        JButton btnEdit = new JButton("Sửa");
        JButton btnDelete = new JButton("Xóa");
        JButton xuatPic = new JButton("Xuất PNG");
        
        designbutton dsg = new designbutton();
        dsg.design(btnAdd);
        dsg.design(btnDelete);
        dsg.design(btnEdit);
        dsg.design(xuatPic);

        btns.add(btnAdd); btns.add(btnEdit); btns.add(btnDelete); btns.add(xuatPic);
        left.add(btns, BorderLayout.SOUTH);

        main.add(left, BorderLayout.EAST);

        // Center
        treePanel = new FamilyTreePanel();
        JScrollPane centerScroll = new JScrollPane(treePanel);
        main.add(centerScroll, BorderLayout.CENTER);

        // Btn
        btnAdd.addActionListener(e -> onAdd());
        btnEdit.addActionListener(e -> onEdit());
        btnDelete.addActionListener(e -> onDelete());
        xuatPic.addActionListener(e -> exportAsImage(treePanel, "FamilyTree.png"));

        listPeople.addListSelectionListener(e -> {
            Person p = listPeople.getSelectedValue();
            treePanel.setSelectedId(p == null ? -1 : p.id);
            treePanel.repaint();
        });
    }

    

    private void loadData() {
        List<Person> persons = db.getAllPersons();
        Map<Integer, Person> map = new HashMap<>();

        listModel.clear();

        for (Person p : persons) map.put(p.id, p);

        // clear children
        for (Person p : map.values()) p.children.clear();

        // build children list
        for (Person p : map.values()) {
            if (p.parentId != null) {
                Person parent = map.get(p.parentId);
                if (parent != null) parent.children.add(p);
            }
        }

        // chọn root chính xác
        Person root = null;
        for (Person p : map.values()) {
            if (isRoot(p, map)) {
                root = p;
                break;
            }
        }

        // gửi dữ liệu cho panel
        treePanel.setPeople(new ArrayList<>(map.values()));
        treePanel.setRootId(root == null ? -1 : root.id);

        // fill list
        for (Person p : map.values()) listModel.addElement(p);

        treePanel.repaint();
    }

    

    private void onAdd() {
        PersonFormDialog dlg = new PersonFormDialog(this, "Thêm thành viên", null, db.getAllPersons());
        dlg.setVisible(true);
        if (dlg.saved) {
            db.insertPerson(dlg.result);
            loadData();
        }
    }

    private void onEdit() {
        Person sel = listPeople.getSelectedValue();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "Hãy chọn 1 người trong danh sách để sửa.");
            return;
        }
        // reload fresh from DB
        Person fromDb = db.getPersonById(sel.id);
        PersonFormDialog dlg = new PersonFormDialog(this, "Sửa thành viên", fromDb, db.getAllPersons());
        dlg.setVisible(true);
        if (dlg.saved) {
            db.updatePerson(dlg.result);
            loadData();
        }
    }

    private void onDelete() {
        Person sel = listPeople.getSelectedValue();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "Hãy chọn 1 người để xóa.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this, "Bạn có chắc muốn xóa: " + sel.name + " ?", "Xác nhận", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            db.deletePerson(sel.id);
            loadData();
        }
    }
    public void exportAsImage(FamilyTreePanel treePanel, String filename) {
        int w = treePanel.getWidth();
        int h = treePanel.getHeight();

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        treePanel.paint(g2);   // vẽ lại panel vào image
        g2.dispose();

        try {
            ImageIO.write(img, "png", new File(filename));
            System.out.println("Đã xuất ảnh: " + filename);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    // ----------------------- main -----------------------
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            FamilyTreeApp a = new FamilyTreeApp();
            a.setVisible(true);
        });
    }


    // Person model
    public static class Person {
        public int id;
        public String name;
        public char gender;
        public Integer parentId;
        public Integer spouseId;
        public List<Person> children = new ArrayList<>();

        public Person() {}
        public Person(int id, String name, char gender, Integer parentId, Integer spouseId) {
            this.id = id; this.name = name; this.gender = gender; this.parentId = parentId; this.spouseId = spouseId;
        }

        @Override
        public String toString() {
            return String.format("[%d] %s (%s)", id, name, gender=='M'?"Nam":"Nữ");
        }
    }

    // Panel that draws the tree
    public class FamilyTreePanel extends JPanel {
    private int rootId = -1;

    private java.util.List<FamilyTreeApp.Person> people = new ArrayList<>();
    private Map<Integer, FamilyTreeApp.Person> map = new HashMap<>();
    private Map<Integer, Rectangle> nodeBounds = new HashMap<>();

    // Layout tunables
    private static final int BOX_W = 140;
    private static final int BOX_H = 50;
    private static final int H_GAP = 30;   // gap between sibling subtrees
    private static final int V_GAP = 120;  // vertical gap between generations
    private static final int SPOUSE_GAP = 20; // gap between spouses inside a family block

    // Interaction
    private int selectedId = -1;

    // For zoom & pan
    private double scale = 1.0;
    private double minScale = 0.2, maxScale = 3.0;
    private double translateX = 0;
    private double translateY = 0;
    private Point lastDragPoint = null;

    // caches used by layout
    private Map<Integer, Integer> widthCache = new HashMap<>();

    public FamilyTreePanel() {
        setBackground(new Color(245,245,245));
        setPreferredSize(new Dimension(1800, 500));

        // Mouse click -> select node
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Point2D p = screenToWorld(e.getPoint());
                for (Map.Entry<Integer, Rectangle> en : nodeBounds.entrySet()) {
                    if (en.getValue().contains((int)p.getX(), (int)p.getY())) {
                        selectedId = en.getKey();
                        repaint();
                        return;
                    }
                }
                selectedId = -1;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isMiddleMouseButton(e) || SwingUtilities.isLeftMouseButton(e)) {
                    lastDragPoint = e.getPoint();
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                lastDragPoint = null;
                setCursor(Cursor.getDefaultCursor());
            }
        });

        // Drag to pan
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (lastDragPoint != null) {
                    Point p = e.getPoint();
                    translateX += (p.getX() - lastDragPoint.getX()) / scale;
                    translateY += (p.getY() - lastDragPoint.getY()) / scale;
                    lastDragPoint = p;
                    repaint();
                }
            }
        });

        // Wheel to zoom (centered at mouse)
        addMouseWheelListener(e -> {
            double delta = -e.getPreciseWheelRotation(); // wheel up => positive
            double factor = Math.pow(1.12, delta);
            double newScale = clamp(scale * factor, minScale, maxScale);

            // keep mouse position stable: translate so that world point under mouse stays
            Point2D before = screenToWorld(e.getPoint());
            scale = newScale;
            Point2D after = screenToWorld(e.getPoint());

            translateX += (before.getX() - after.getX());
            translateY += (before.getY() - after.getY());
            repaint();
        });
    }

    public void setRootId(int id) {
            this.rootId = id;
            layoutTree();
    }

    public void setPeople(java.util.List<FamilyTreeApp.Person> people) {
        this.people = people == null ? new ArrayList<>() : people;
        map.clear();
        for (FamilyTreeApp.Person p : this.people) map.put(p.id, p);
        // rebuild children lists defensively
        for (FamilyTreeApp.Person p : this.people) p.children = new ArrayList<>();
        for (FamilyTreeApp.Person p : this.people) {
            if (p.parentId != null && map.containsKey(p.parentId)) {
                map.get(p.parentId).children.add(p);
            }
        }
        selectedId = -1;
        layoutTree();
        repaint();
    }

    public void setSelectedId(int id) {
        this.selectedId = id;
    }

    // Helper to get spouse object
    private FamilyTreeApp.Person getSpouse(FamilyTreeApp.Person p) {
        if (p == null || p.spouseId == null) return null;
        return map.get(p.spouseId);
    }

    // Main entry for layout: find root(s), compute widths and layout
    public void layoutTree() {
        nodeBounds.clear();
        widthCache.clear();
        if (people == null || people.isEmpty()) return;

        // pick root(s): nodes with no parent and spouse's parent also null (similar to your isRoot)
        FamilyTreeApp.Person root = null;
        for (FamilyTreeApp.Person p : people) {
            boolean candidate = (p.parentId == null);
            if (candidate && p.spouseId != null && map.containsKey(p.spouseId)) {
                FamilyTreeApp.Person sp = map.get(p.spouseId);
                if (sp != null && sp.parentId != null) candidate = false;
            }
            if (candidate) { root = p; break; }
        }
        if (root == null) root = people.get(0);

        // compute widths
        computeSubtreeWidth(root);

        // layout starting at origin
        int startX = 50;
        int startY = 50;
        layoutSubtree(root, startX, startY);

        // compute preferred size
        int maxX = 0, maxY = 0;
        for (Rectangle r : nodeBounds.values()) {
            maxX = Math.max(maxX, r.x + r.width);
            maxY = Math.max(maxY, r.y + r.height);
        }
        int prefW = (int)((maxX + 200));
        int prefH = (int)((maxY + 200));
        setPreferredSize(new Dimension(prefW, prefH));
        revalidate();
    }

    // Recursively compute subtree pixel width. Returns width in pixels.
    private int computeSubtreeWidth(FamilyTreeApp.Person p) {
        if (p == null) return 0;
        if (widthCache.containsKey(p.id)) return widthCache.get(p.id);

        FamilyTreeApp.Person spouse = getSpouse(p);
        boolean hasSpouse = spouse != null;

        int selfWidth = hasSpouse ? (BOX_W * 2 + SPOUSE_GAP) : BOX_W;

        // collect children from both spouses
        List<FamilyTreeApp.Person> children = new ArrayList<>(p.children);
        if (hasSpouse && spouse.children != null) {
            for (FamilyTreeApp.Person c : spouse.children) if (!children.contains(c)) children.add(c);
        }

        if (children.isEmpty()) {
            widthCache.put(p.id, selfWidth);
            return selfWidth;
        }

        int total = 0;
        for (int i = 0; i < children.size(); i++) {
            FamilyTreeApp.Person c = children.get(i);
            int cw = computeSubtreeWidth(c);
            total += cw;
            if (i < children.size() - 1) total += H_GAP;
        }

        int res = Math.max(selfWidth, total);
        widthCache.put(p.id, res);
        return res;
    }

    // Layout subtree into nodeBounds. x,y is top-left of this subtree block.
    // returns the width of this subtree block.
    private int layoutSubtree(FamilyTreeApp.Person p, int x, int y) {
        if (p == null) return 0;

        FamilyTreeApp.Person spouse = getSpouse(p);
        boolean hasSpouse = spouse != null;

        int blockWidth = computeSubtreeWidth(p);
        int selfWidth = hasSpouse ? (BOX_W * 2 + SPOUSE_GAP) : BOX_W;

        // center parent block inside the subtree block
        int px = x + (blockWidth - selfWidth) / 2;

        // put primary person at px
        Rectangle rP = new Rectangle(px, y, BOX_W, BOX_H);
        nodeBounds.put(p.id, rP);

        // put spouse if any to the right of p
        if (hasSpouse && map.containsKey(spouse.id)) {
            Rectangle rS = new Rectangle(px + BOX_W + SPOUSE_GAP, y, BOX_W, BOX_H);
            nodeBounds.put(spouse.id, rS);
        }

        // children
        List<FamilyTreeApp.Person> children = new ArrayList<>(p.children);
        if (hasSpouse && spouse.children != null) {
            for (FamilyTreeApp.Person c : spouse.children) if (!children.contains(c)) children.add(c);
        }

        if (children.isEmpty()) {
            return blockWidth;
        }

        int childY = y + BOX_H + V_GAP;
        int curX = x;
        for (FamilyTreeApp.Person c : children) {
            int cw = computeSubtreeWidth(c);
            layoutSubtree(c, curX, childY);
            curX += cw + H_GAP;
        }

        return blockWidth;
    }

    // Utility to clamp values
    private double clamp(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }

    // Convert screen coordinates (mouse) to world coordinates (unzoomed/panned layout)
    private Point2D screenToWorld(Point p) {
        double wx = (p.getX() / scale) - translateX;
        double wy = (p.getY() / scale) - translateY;
        return new Point2D.Double(wx, wy);
    }

    // Convert world to screen
    private Point worldToScreen(Point2D w) {
        int sx = (int)((w.getX() + translateX) * scale);
        int sy = (int)((w.getY() + translateY) * scale);
        return new Point(sx, sy);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();

        // Zoom and move
        AffineTransform at = new AffineTransform();
        at.translate(translateX * scale, translateY * scale);
        at.scale(scale, scale);
        g2.transform(at);

        // Antialiasing for nicer lines and text
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setStroke(new BasicStroke(2f));

        if (people == null || people.isEmpty()) {
            g2.setColor(Color.DARK_GRAY);
            g2.drawString("No data", 20, 20);
            g2.dispose();
            return;
        }

        // Vẽ đường nối cha-con
        g2.setColor(new Color(120,120,120));
        for (FamilyTreeApp.Person p : people) {
            Rectangle r = nodeBounds.get(p.id);
            if (r == null) continue;
            for (FamilyTreeApp.Person c : p.children) {
                Rectangle rc = nodeBounds.get(c.id);
                if (rc == null) continue;
                int x1 = r.x + r.width/2;
                int y1 = r.y + r.height;
                int x2 = rc.x + rc.width/2;
                int y2 = rc.y;
                g2.drawLine(x1, y1, x2, y2);
            }
        }

        // Draw spouse connectors (one per couple)
        Set<Long> drawnCouples = new HashSet<>();
        for (FamilyTreeApp.Person p : people) {
            if (p.spouseId == null) continue;
            FamilyTreeApp.Person sp = map.get(p.spouseId);
            if (sp == null) continue;
            long key = Math.min(p.id, sp.id) * 100000L + Math.max(p.id, sp.id);
            if (drawnCouples.contains(key)) continue;
            drawnCouples.add(key);
            Rectangle ra = nodeBounds.get(Math.min(p.id, sp.id));
            Rectangle rb = nodeBounds.get(Math.max(p.id, sp.id));
            Rectangle rA = nodeBounds.get(p.id);
            Rectangle rB = nodeBounds.get(sp.id);
            if (rA != null && rB != null) {
                int startX = rA.x + rA.width;
                int startY = rA.y + rA.height/2;
                int endX   = rB.x;
                int endY   = rB.y + rB.height/2;
                g2.setColor(Color.GRAY);
                g2.drawLine(startX, startY, endX, endY);
            }
        }

        // Vẽ Node
        for (FamilyTreeApp.Person p : people) {
            Rectangle r = nodeBounds.get(p.id);
            if (r == null) continue;
            Color fill = (p.gender == 'M') ? new Color(155, 199, 255) : new Color(255, 188, 220);
            g2.setColor(fill);
            g2.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font("Arial", Font.BOLD, 12));
            g2.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);

            // Đánh dấu node
            if (p.id == selectedId) {
                g2.setColor(Color.ORANGE);
                g2.setStroke(new BasicStroke(3f));
                g2.drawRoundRect(r.x-3, r.y-3, r.width+6, r.height+6, 10, 10);
                g2.setStroke(new BasicStroke(2f));
            }

            // Tên cho Node
            g2.setColor(Color.BLACK);
            FontMetrics fm = g2.getFontMetrics();
            String text = p.name == null ? "" : p.name;
            int tx = r.x + (r.width - fm.stringWidth(text)) / 2;
            int ty = r.y + (r.height + fm.getAscent()) / 2 - 4;
            g2.drawString(text, tx, ty);

            // Tag giới tính
            String gtag = (p.gender == 'M') ? "Nam" : "Nữ";
            g2.setFont(g2.getFont().deriveFont(11f));
            g2.drawString(gtag, r.x + 8, r.y + r.height - 6);
            g2.setFont(g2.getFont().deriveFont(12f));
        }

        g2.dispose();
    }


}

    // Thêm/Sửa
    static class PersonFormDialog extends JDialog {
        public boolean saved = false;
        public Person result;

        private JTextField txtName;
        private JComboBox<String> cbGender;
        private JComboBox<Person> cbParent;
        private JComboBox<Person> cbSpouse;

        public PersonFormDialog(Frame owner, String title, Person existing, java.util.List<Person> allPeople) {
            super(owner, title, true);
            setSize(420, 260);
            setLocationRelativeTo(owner);
            setLayout(new BorderLayout(8,8));

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(6,6,6,6);
            c.fill = GridBagConstraints.HORIZONTAL;

            c.gridx=0; c.gridy=0; form.add(new JLabel("Tên:"), c);
            c.gridx=1; txtName = new JTextField(20); form.add(txtName, c);

            c.gridx=0; c.gridy=1; form.add(new JLabel("Giới tính:"), c);
            c.gridx=1; cbGender = new JComboBox<>(new String[]{"Nam", "Nữ"}); form.add(cbGender, c);

            c.gridx=0; c.gridy=2; form.add(new JLabel("Cha/Mẹ:"), c);
            c.gridx=1; cbParent = new JComboBox<>();
            cbParent.addItem(null);
            for (Person p : allPeople) cbParent.addItem(p);
            form.add(cbParent, c);

            c.gridx=0; c.gridy=3; form.add(new JLabel("Vợ/Chồng (id):"), c);
            c.gridx=1; cbSpouse = new JComboBox<>();
            cbSpouse.addItem(null);
            for (Person p : allPeople) cbSpouse.addItem(p);
            form.add(cbSpouse, c);

            add(form, BorderLayout.CENTER);

            JPanel b = new JPanel();
            JButton btnOk = new JButton("Lưu");
            JButton btnCancel = new JButton("Hủy");
            b.add(btnOk); b.add(btnCancel);
            add(b, BorderLayout.SOUTH);

            if (existing != null) {
                txtName.setText(existing.name);
                cbGender.setSelectedItem(existing.gender=='M'?"Nam":"Nữ");
                // find parent selection
                if (existing.parentId != null) {
                    for (int i=0;i<cbParent.getItemCount();i++) {
                        Person it = cbParent.getItemAt(i);
                        if (it != null && it.id == existing.parentId) { cbParent.setSelectedIndex(i); break;}
                    }
                } else cbParent.setSelectedIndex(0);
                if (existing.spouseId != null) {
                    for (int i=0;i<cbSpouse.getItemCount();i++) {
                        Person it = cbSpouse.getItemAt(i);
                        if (it != null && it.id == existing.spouseId) { cbSpouse.setSelectedIndex(i); break;}
                    }
                } else cbSpouse.setSelectedIndex(0);
            }

            btnOk.addActionListener(e -> {
                String name = txtName.getText().trim();
                if (name.isEmpty()) { JOptionPane.showMessageDialog(this, "Tên không được để trống"); return; }
                Person p = new Person();
                if (existing != null) p.id = existing.id;
                p.name = name;
                p.gender = cbGender.getSelectedItem().equals("Nam") ? 'M' : 'F';
                Person par = (Person) cbParent.getSelectedItem();
                p.parentId = par == null ? null : par.id;
                Person sp = (Person) cbSpouse.getSelectedItem();
                p.spouseId = sp == null ? null : sp.id;
                result = p;
                saved = true;
                dispose();
            });
            btnCancel.addActionListener(e -> dispose());
        }
    }

    // CRUD
    static class DBHelper {
        private String url, user, pass;

        public DBHelper(String url, String user, String pass) {
            this.url = url; this.user = user; this.pass = pass;
            try {
                Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
            } catch (ClassNotFoundException ex) {
                // driver not found
                System.err.println("SQLServer JDBC driver not found. Add it to classpath.");
            }
        }

        private Connection getConn() throws SQLException {
            return DriverManager.getConnection(url, user, pass);
        }

        public java.util.List<Person> getAllPersons() {
            java.util.List<Person> list = new ArrayList<>();
            String sql = "SELECT id, name, gender, parent_id, spouse_id FROM Persons ORDER BY id";
            try (Connection c = getConn(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Person p = new Person();
                    p.id = rs.getInt("id");
                    p.name = rs.getString("name");
                    p.gender = rs.getString("gender").charAt(0);
                    int pid = rs.getInt("parent_id"); if (rs.wasNull()) p.parentId = null; else p.parentId = pid;
                    int sid = rs.getInt("spouse_id"); if (rs.wasNull()) p.spouseId = null; else p.spouseId = sid;
                    list.add(p);
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(null, "Lỗi khi load dữ liệu từ DB: " + ex.getMessage());
            }
            return list;
        }

        public Person getPersonById(int id) {
            String sql = "SELECT id, name, gender, parent_id, spouse_id FROM Persons WHERE id = ?";
            try (Connection c = getConn(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Person p = new Person();
                        p.id = rs.getInt("id");
                        p.name = rs.getString("name");
                        p.gender = rs.getString("gender").charAt(0);
                        int pid = rs.getInt("parent_id"); if (rs.wasNull()) p.parentId = null; else p.parentId = pid;
                        int sid = rs.getInt("spouse_id"); if (rs.wasNull()) p.spouseId = null; else p.spouseId = sid;
                        return p;
                    }
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            return null;
        }

        public boolean insertPerson(Person p) {
            String sql = "INSERT INTO Persons(name, gender, parent_id, spouse_id) VALUES(?, ?, ?, ?)";
            try (Connection c = getConn(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, p.name);
                ps.setString(2, String.valueOf(p.gender));
                if (p.parentId == null) ps.setNull(3, Types.INTEGER);
                else ps.setInt(3, p.parentId);
                if (p.spouseId == null) ps.setNull(4, Types.INTEGER);
                else ps.setInt(4, p.spouseId);
                ps.executeUpdate();
                return true;
            } catch (SQLException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(null, "Lỗi khi thêm: " + ex.getMessage());
                return false;
            }
        }

        public boolean updatePerson(Person p) {
            String sql = "UPDATE Persons SET name=?, gender=?, parent_id=?, spouse_id=? WHERE id=?";
            try (Connection c = getConn(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, p.name);
                ps.setString(2, String.valueOf(p.gender));
                if (p.parentId == null) ps.setNull(3, Types.INTEGER);
                else ps.setInt(3, p.parentId);
                if (p.spouseId == null) ps.setNull(4, Types.INTEGER);
                else ps.setInt(4, p.spouseId);
                ps.setInt(5, p.id);
                ps.executeUpdate();
                return true;
            } catch (SQLException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(null, "Lỗi khi cập nhật: " + ex.getMessage());
                return false;
            }
        }

        public boolean deletePerson(int id) {
            String sql = "DELETE FROM Persons WHERE id = ?";
            try (Connection c = getConn(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.executeUpdate();
                return true;
            } catch (SQLException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(null, "Lỗi khi xóa: " + ex.getMessage());
                return false;
            }
        }
    }
    
}
