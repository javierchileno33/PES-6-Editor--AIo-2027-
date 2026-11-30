/*
 * Copyright 2008-9 Compulsion
 * <pes_compulsion@yahoo.co.uk>
 * <http://www.purplehaze.eclipse.co.uk/>
 * <http://uk.geocities.com/pes_compulsion/>
 *
 * This file is part of PES Editor.
 *
 * PES Editor is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * PES Editor is distributed in the hope that it will be useful, * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with PES Editor.  If not, see <http://www.gnu.org/licenses/>.
 */
package editor;

import java.awt.BorderLayout;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

public class PlayerDialog extends JDialog {// implements ListSelectionListener,
											// MouseListener {
	OptionFile of;

	// OptionFile of2;
	// OptionFile of2;
	// JButton cancelBut;
	// JButton importBut;
	// JLabel fileLabel;
	// JLabel oldPlLabel;
	// PlayerList plList;
	// InfoPanel2 infoPanel;
	// boolean of2Open;
	int index;

	Player player;

	GeneralAbilityPanel genPanel;

	PositionPanel posPanel;

	Ability99Panel abiPanel;

	SpecialAbilityPanel spePanel;
	
	JButton psdButton;

	JButton acceptButton;

	JButton cancelButton;

	JButton importButton;

	// int replacement;

	PlayerImportDialog plImpDia;

	// name, shirt name and squad number (the number belongs to the team the
	// dialog was opened from; -1 = opened without a team)
	final JTextField nameField = new JTextField(15);
	final JTextField shirtField = new JTextField(15);
	final JTextField numField = new JTextField(3);
	private int numAdr = -1;
	private int[] otherNums = new int[0];

	PlayerDialog thisForm;

	public PlayerDialog(Frame owner, OptionFile opf, PlayerImportDialog pid) {
		super(owner, "Edit Player", true);
		thisForm = this;
		JPanel panel = new JPanel();
		JPanel lPanel = new JPanel(new BorderLayout());
		JPanel bPanel = new JPanel();
		acceptButton = new JButton("Accept");
		acceptButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent a) {
				if (checkIdentity() && check()) {
					updateIdentity();
					updateStats();
					setVisible(false);
				}
			}
		});
		CancelButton cancelButton = new CancelButton(this);
		importButton = new JButton("Import (OF2)");
		importButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent i) {
				// System.out.println(index);
				plImpDia.show(index);
				setVisible(false);
			}
		});

		psdButton = new JButton("Paste PSD Stats");
		psdButton.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent a){
				new PSDStatPaste(owner,thisForm);
			}
		});

		of = opf;
		plImpDia = pid;
		// of2 = opf2;
		genPanel = new GeneralAbilityPanel(of);
		posPanel = new PositionPanel(of);
		abiPanel = new Ability99Panel(of);
		spePanel = new SpecialAbilityPanel(of);

		JPanel idPanel = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 2));
		idPanel.setBorder(BorderFactory.createTitledBorder("Name and shirt"));
		idPanel.add(new JLabel("Name"));
		nameField.setToolTipText("Player name (up to 15 letters)");
		idPanel.add(nameField);
		idPanel.add(new JLabel("Shirt"));
		shirtField.setToolTipText("What his shirt says: up to 15 characters, A-Z, dot, space and _ "
				+ "(accents are removed, the game has no others)");
		idPanel.add(shirtField);
		idPanel.add(new JLabel("Number"));
		numField.setToolTipText("Shirt number in this team (1-99)");
		idPanel.add(numField);

		bPanel.add(acceptButton);
		bPanel.add(cancelButton);
		bPanel.add(psdButton);
		bPanel.add(importButton);
		JPanel top = new JPanel(new BorderLayout());
		top.add(idPanel, BorderLayout.NORTH);
		top.add(genPanel, BorderLayout.CENTER);
		lPanel.add(top, BorderLayout.NORTH);
		lPanel.add(posPanel, BorderLayout.CENTER);
		lPanel.add(bPanel, BorderLayout.SOUTH);
		panel.add(lPanel);
		panel.add(abiPanel);
		panel.add(spePanel);
		getContentPane().add(panel);
		pack();
		setResizable(false);
	}

	public void show(Player p) {
		show(p, -1, null);
	}

	/**
	 * numAddress: option file address of his number in the team he is edited
	 * from (byte = number - 1, 0xFF = none), -1 if none; others: the numbers of
	 * his team mates (to avoid two players with the same number).
	 */
	public void show(Player p, int numAddress, int[] others) {
		numAdr = numAddress;
		otherNums = others == null ? new int[0] : others;
		nameField.setText(p.name.startsWith("<") ? "" : p.name);
		shirtField.setText(p.getShirtName().trim());
		if (numAdr >= 0) {
			int n = of.toInt(of.data[numAdr]) + 1;
			numField.setText(n == 256 ? "" : String.valueOf(n));
			numField.setEnabled(true);
		} else {
			numField.setText("");
			numField.setEnabled(false);
			numField.setToolTipText("Open the player from Squad and tactics of a team to change his number there");
		}
		index = p.index;
		player = p;
		setTitle("Edit Player - " + String.valueOf(index) + " - " + p.name);
		if (plImpDia.of2Open) {
			importButton.setVisible(true);
		} else {
			importButton.setVisible(false);
		}
		genPanel.load(index);
		posPanel.load(index);
		abiPanel.load(index);
		spePanel.load(index);
		setVisible(true);
	}

	/** Name, shirt and number; shows what is wrong. */
	private boolean checkIdentity() {
		String n = nameField.getText().trim();
		if (n.length() == 0 || n.length() > 15) {
			JOptionPane.showMessageDialog(this, "The name must have 1 to 15 letters.", "Edit Player",
					JOptionPane.WARNING_MESSAGE);
			return false;
		}
		if (shirtText().length() > 15) {
			JOptionPane.showMessageDialog(this, "The shirt name can have up to 15 characters.", "Edit Player",
					JOptionPane.WARNING_MESSAGE);
			return false;
		}
		if (numAdr >= 0) {
			String t = numField.getText().trim();
			if (t.length() > 0) {
				int v;
				try {
					v = Integer.parseInt(t);
				} catch (NumberFormatException e) {
					v = -1;
				}
				if (v < 1 || v > 99) {
					JOptionPane.showMessageDialog(this, "The number must be between 1 and 99.", "Edit Player",
							JOptionPane.WARNING_MESSAGE);
					return false;
				}
				for (int o : otherNums) {
					if (o == v) {
						JOptionPane.showMessageDialog(this, "Another player of this team already has number " + v
								+ ".", "Edit Player", JOptionPane.WARNING_MESSAGE);
						return false;
					}
				}
			}
		}
		return true;
	}

	/** Shirt name as the game can show it: capitals A-Z, dot, space and _ only. */
	String shirtText() {
		String t = java.text.Normalizer.normalize(shirtField.getText(), java.text.Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "").toUpperCase();
		return t.replaceAll("[^A-Z ._]", " ").replaceAll("\\s+$", "");
	}

	private void updateIdentity() {
		Player p = new Player(of, index, 0);
		String n = nameField.getText().trim();
		if (!n.equals(p.name)) {
			// renaming clears the callname in PES Editor; keep the voice he had
			int call = Stats.getValue(of, index, Stats.callName);
			p.setName(n);
			Stats.setValue(of, index, Stats.callName, call);
		}
		String sh = shirtText();
		if (!sh.equals(p.getShirtName().trim())) {
			p.setShirtName(sh);
		}
		if (numAdr >= 0) {
			String t = numField.getText().trim();
			of.data[numAdr] = t.length() == 0 ? (byte) 0xFF : (byte) (Integer.parseInt(t) - 1);
		}
	}

	private boolean check() {
		boolean ok = true;
		int v;
		for (int i = 0; i < abiPanel.ability99.length; i++) {
			try {
				v = new Integer(abiPanel.field[i].getText()).intValue();
				if (v < 1 || v > 99) {
					ok = false;
				}
			} catch (NumberFormatException nfe) {
				ok = false;
			}
		}
		try {
			v = new Integer(genPanel.heightField.getText()).intValue();
			if (v < 148 || v > 211) {
				ok = false;
			}
		} catch (NumberFormatException nfe) {
			ok = false;
		}
		try {
			v = new Integer(genPanel.weightField.getText()).intValue();
			if (v < 1 || v > 127) {
				ok = false;
			}
		} catch (NumberFormatException nfe) {
			ok = false;
		}
		try {
			v = new Integer(genPanel.ageField.getText()).intValue();
			if (v < 15 || v > 46) {
				ok = false;
			}
		} catch (NumberFormatException nfe) {
			ok = false;
		}
		return ok;
	}

	private void updateStats() {
		for (int i = 0; i < Stats.roles.length; i++) {
			if (i != 1) {
				Stats.setValue(of, index, Stats.roles[i], boToInt(posPanel.checkBox[i].isSelected()));
			}
		}
		int v = 0;
		for (int i = 0; i < Stats.roles.length; i++) {
			if (((String) (posPanel.regBox.getSelectedItem()))
					.equals(Stats.roles[i].name)) {
				v = i;
			}
		}
		Stats.setValue(of, index, Stats.regPos, v);
		
		Stats.setValue(of, index, Stats.height, genPanel.heightField.getText());

		int item = genPanel.footBox.getSelectedIndex();
		int foot = item / 3;
		int side = item - (foot * 3);
		Stats.setValue(of, index, Stats.foot, foot);
		Stats.setValue(of, index, Stats.favSide, side);
		Stats.setValue(of, index, Stats.wfa, (String) (genPanel.wfaBox.getSelectedItem()));
		Stats.setValue(of, index, Stats.wff, (String) (genPanel.wffBox.getSelectedItem()));
		
		for (int i = 0; i < Stats.ability99.length; i++) {
			Stats.setValue(of, index, Stats.ability99[i], abiPanel.field[i].getText());
		}

		Stats.setValue(of, index, Stats.consistency, (String) (genPanel.consBox.getSelectedItem()));
		Stats.setValue(of, index, Stats.condition, (String) (genPanel.condBox.getSelectedItem()));

		for (int i = 0; i < Stats.abilitySpecial.length; i++) {
			Stats.setValue(of, index, Stats.abilitySpecial[i], boToInt(spePanel.checkBox[i].isSelected()));
		}
		
		Stats.setValue(of, index, Stats.injury, (String) (genPanel.injuryBox.getSelectedItem()));
		Stats.setValue(of, index, Stats.freekick, (String) (genPanel.fkBox.getSelectedItem()));
		Stats.setValue(of, index, Stats.pkStyle, (String) (genPanel.pkBox.getSelectedItem()));
		Stats.setValue(of, index, Stats.age, genPanel.ageField.getText());
		Stats.setValue(of, index, Stats.weight, genPanel.weightField.getText());
		Stats.setValue(of, index, Stats.nationality, (String) (genPanel.nationBox.getSelectedItem()));
		Stats.setValue(of, index, Stats.dribSty, (String) (genPanel.dribBox.getSelectedItem()));
		Stats.setValue(of, index, Stats.dkSty, (String) (genPanel.dkBox.getSelectedItem()));

		Stats.setValue(of, index, Stats.abilityEdited, 1);
	}

	private int boToInt(boolean b) {
		int i = 0;
		if (b) {
			i = 1;
		}
		return i;
	}

}
