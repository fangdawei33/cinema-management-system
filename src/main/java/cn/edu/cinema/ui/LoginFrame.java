package cn.edu.cinema.ui;

import cn.edu.cinema.service.CinemaService;
import java.awt.*;
import java.util.Arrays;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public final class LoginFrame extends JFrame {
  static {
    Ui.setup();
  }

  private final JTextField username = Ui.field("", 22);
  private final JPasswordField password = new JPasswordField(22);
  private final JButton submit = Ui.primary("登录系统", this::login);
  private final JButton register = Ui.button("没有账号？立即注册", this::register);
  private boolean busy;

  public LoginFrame() {
    super("影院排片与售票 · 登录");
    Ui.setup();
    setDefaultCloseOperation(EXIT_ON_CLOSE);
    setIconImage(CinemaArt.logo());
    setSize(948, 644);
    setMinimumSize(new Dimension(846, 596));
    setLocationRelativeTo(null);
    JPanel base = new JPanel(new GridLayout(1, 2));
    base.add(CinemaArt.cover());
    JPanel right = new JPanel(new BorderLayout());
    CustomerView.titleBar(this);
    right.setBackground(CustomerView.BG);
    CustomerView.field(username);
    CustomerView.field(password);
    CustomerView.style(submit, true);
    CustomerView.style(register, false);
    register.setBackground(CustomerView.BG);
    right.setBorder(new EmptyBorder(42, 54, 26, 54));
    JPanel middle = Ui.panel(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.anchor = GridBagConstraints.WEST;
    c.insets = new Insets(8, 0, 8, 0);
    c.gridy = 0;
    middle.add(Ui.bold("欢迎回来", 29, CustomerView.INK), c);
    c.gridy++;
    middle.add(Ui.label("使用影院账号登录", 14, CustomerView.MUTED), c);
    c.insets = new Insets(22, 0, 5, 0);
    username.putClientProperty("JTextField.placeholderText", "请输入账号");
    password.putClientProperty("JTextField.placeholderText", "请输入密码");
    username.putClientProperty(
        "JTextField.leadingIcon", CinemaArt.icon("user", 18, CustomerView.MUTED));
    password.putClientProperty(
        "JTextField.leadingIcon", CinemaArt.icon("key", 18, CustomerView.MUTED));
    c.gridy++;
    middle.add(Ui.label("账号", 14, CustomerView.INK), c);
    c.gridy++;
    c.insets = new Insets(4, 0, 8, 0);
    middle.add(username, c);
    c.gridy++;
    middle.add(Ui.label("密码", 14, CustomerView.INK), c);
    c.gridy++;
    password.setMargin(new Insets(11, 12, 11, 12));
    username.setMargin(new Insets(11, 12, 11, 12));
    submit.setMargin(new Insets(12, 14, 12, 14));
    register.putClientProperty("JButton.buttonType", "borderless");
    register.setForeground(CustomerView.ACCENT);
    register.setText("没有账号？  注册购票账号");
    middle.add(password, c);
    c.gridy++;
    c.insets = new Insets(20, 0, 8, 0);
    middle.add(submit, c);
    c.gridy++;
    c.insets = new Insets(4, 0, 8, 0);
    middle.add(register, c);
    right.add(middle, BorderLayout.CENTER);
    JLabel note = Ui.label("KingbaseES V9    /    课程设计 · 模拟支付", 12, CustomerView.MUTED);
    note.setHorizontalAlignment(SwingConstants.CENTER);
    right.add(note, BorderLayout.SOUTH);
    base.add(right);
    setContentPane(base);
    getRootPane().setDefaultButton(submit);
  }

  private void login() {
    if (busy) return;
    String name = username.getText().trim();
    char[] secret = password.getPassword();
    if (name.isEmpty() || secret.length == 0) {
      Arrays.fill(secret, '\0');
      JOptionPane.showMessageDialog(this, "请输入账号和密码。");
      return;
    }
    setBusy(true);
    new SwingWorker<CinemaService, Void>() {
      protected CinemaService doInBackground() throws Exception {
        try {
          return CinemaService.login(name, secret);
        } finally {
          Arrays.fill(secret, '\0');
        }
      }

      protected void done() {
        setBusy(false);
        password.setText("");
        try {
          openSession(get());
        } catch (Exception ex) {
          Ui.error(LoginFrame.this, ex);
        }
      }
    }.execute();
  }

  private void setBusy(boolean value) {
    busy = value;
    submit.setText(value ? "正在登录…" : "登录系统");
    submit.setEnabled(!value);
    register.setEnabled(!value);
    username.setEnabled(!value);
    password.setEnabled(!value);
  }

  private void register() {
    if (!busy) new RegisterDialog(this, this::openSession).setVisible(true);
  }

  private void openSession(CinemaService session) {
    MainFrame frame = new MainFrame(session);
    frame.setVisible(true);
    dispose();
  }
}
