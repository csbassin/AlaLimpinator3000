package org.see.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.JProgressBar;
import java.awt.Color;
import javax.swing.JLabel;
import java.awt.Font;
import javax.swing.JTextArea;

public class MailStatusDialog extends JDialog {

	private static final long serialVersionUID = 1L;
	private final JPanel contentPanel = new JPanel();
	//private int contador = 0;
	//private final int totalEmails;
	//private final int percentageToIncreaseAfterEachUpdate;
	private JLabel lblText;
	
	
	public MailStatusDialog(/*int totalEmails*/) {
		//this.totalEmails = totalEmails;
		//this.percentageToIncreaseAfterEachUpdate = 100/this.totalEmails;
		setBounds(100, 100, 450, 150);
		this.setTitle("Enviando Emails");
		getContentPane().setLayout(new BorderLayout());
		contentPanel.setBackground(Color.DARK_GRAY);
		contentPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
		getContentPane().add(contentPanel, BorderLayout.CENTER);
		contentPanel.setLayout(null);
		
		lblText = new JLabel("New label");
		lblText.setFont(new Font("Noto Sans", Font.PLAIN, 14));
		lblText.setForeground(Color.WHITE);
		lblText.setBackground(Color.DARK_GRAY);
		lblText.setBounds(12, 12, 426, 31);
		contentPanel.add(lblText);
	}
	public void update(String addr) {
		//progressBar.setValue(progressBar.getValue()+percentageToIncreaseAfterEachUpdate);
		lblText.setText("Enviando e-mail para: "+addr);
	}
}
