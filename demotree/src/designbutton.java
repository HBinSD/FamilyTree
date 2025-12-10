import java.awt.Color;
import java.awt.Font;

import javax.swing.JButton;

public class designbutton {
    public void design(JButton btn) {
        btn.setFont(new Font("Inter", Font.BOLD, 12));
        btn.setBackground(new Color(0xFFCCFF));
        btn.setFocusPainted(false);
    }
}
