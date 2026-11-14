package org.petschko.rpgmakermv.decrypt.gui;

import org.petschko.lib.Const;
import org.petschko.lib.File;
import org.petschko.lib.Functions;
import org.petschko.lib.exceptions.PathException;
import org.petschko.lib.gui.*;
import org.petschko.lib.gui.notification.ErrorWindow;
import org.petschko.lib.gui.notification.InfoWindow;
import org.petschko.rpgmakermv.decrypt.*;

import javax.swing.*;
import javax.swing.JOptionPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Desktop;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;

/**
 * @author Peter Dragicevic
 */
public class GUI {
	private JFrame mainWindow;
	private Menu mainMenu;
	private JPanel windowPanel = new JPanel(new BorderLayout());
	JPanel projectFilesPanel = new JPanel();
	JList<java.io.File> fileList = new JList<>();
	private About guiAbout;
	ProjectInfo projectInfo = new ProjectInfo();
	private RPG_Project rpgProject = null;
	private Decrypter decrypter = null;
	private final JTextField sourceField = new JTextField();
	private final JTextField outputField = new JTextField();
	private final JLabel status = new JLabel("Selecciona la carpeta del juego.");
	private final JButton chooseProject = new JButton("Elegir carpeta del juego…");
	private final JButton chooseOutput = new JButton("Cambiar carpeta base…");
	private final JButton showOutput = new JButton("Abrir carpeta");
	private final JButton decryptAll = new JButton("Desencriptar archivos");
	private boolean extractionRunning;

	private void refreshActions() {
		boolean ready = !extractionRunning;
		for (JMenu menu : new JMenu[] {mainMenu.file, mainMenu.options, mainMenu.tools, mainMenu.info})
			menu.setEnabled(ready);
		mainMenu.decrypt.setEnabled(ready && rpgProject != null && !rpgProject.getEncryptedFiles().isEmpty());
		mainMenu.encrypt.setEnabled(ready && rpgProject != null && !rpgProject.getResourceFiles().isEmpty());
		chooseProject.setEnabled(ready);
		chooseOutput.setEnabled(ready);
		boolean hasOutput = Files.isDirectory(projectOutputDirectory());
		showOutput.setEnabled(hasOutput);
		mainMenu.openOutputDirExplorer.setEnabled(hasOutput);
		mainMenu.doClearOutputDir.setEnabled(ready && hasOutput && rpgProject != null);
		decryptAll.setEnabled(ready && mainMenu.allFiles.isEnabled() && rpgProject != null);
	}

	void setExtractionRunning(boolean running) {
		extractionRunning = running;
		refreshActions();
	}

	boolean isExtractionRunning() {
		return extractionRunning;
	}

	void setStatus(String message) {
		status.setText(message);
	}

	void refreshProjectPaths() {
		sourceField.setText(rpgProject == null ? "" : rpgProject.getPath());
		sourceField.setCaretPosition(0);
		outputField.setText(projectOutputDirectory().toString());
		outputField.setToolTipText(outputField.getText());
		outputField.setCaretPosition(0);
		refreshActions();
	}

	void startDecryption() {
		if (!extractionRunning && mainMenu.allFiles.isEnabled() && rpgProject != null)
			new WorkerDecryption(this, rpgProject.getEncryptedFiles()).actionPerformed(null);
	}

	boolean confirmClearOutput(Path folder) {
		if (!Files.exists(folder))
			return false;
		try {
			validateProjectOutput(folder);
			Path realFolder = folder.toRealPath();
			Path appFolder = App.applicationFolder().toRealPath();
			Path gameFolder = rpgProject == null ? null : Paths.get(rpgProject.getPath()).toRealPath();
			if (realFolder.getParent() == null || appFolder.startsWith(realFolder)
					|| (gameFolder != null && (gameFolder.startsWith(realFolder) || realFolder.startsWith(gameFolder)))) {
				JOptionPane.showMessageDialog(mainWindow, "Elige una carpeta de salida independiente para vaciarla.",
						"Carpeta de destino", JOptionPane.WARNING_MESSAGE);
				return false;
			}
			try (java.util.stream.Stream<Path> entries = Files.walk(folder)) {
				if (entries.anyMatch(path -> Files.isSymbolicLink(path) || containsRedirect(folder, realFolder, path)))
					throw new IOException("La carpeta contiene enlaces a otras ubicaciones.");
			}
		} catch (Exception error) {
			JOptionPane.showMessageDialog(mainWindow, error.getMessage(),
					"No se pudo validar el destino", JOptionPane.ERROR_MESSAGE);
			return false;
		}
		return JOptionPane.showConfirmDialog(mainWindow,
				"Se eliminará todo el contenido de esta carpeta:\n" + folder + "\n\n¿Vaciar la carpeta?",
				"Vaciar carpeta de destino", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
				== JOptionPane.YES_OPTION;
	}

	private boolean containsRedirect(Path root, Path realRoot, Path path) {
		try {
			return !path.toRealPath().equals(realRoot.resolve(root.relativize(path)));
		} catch (IOException error) {
			return true;
		}
	}

	Path projectOutputDirectory() {
		Path base = Paths.get(App.outputDir);
		if (rpgProject == null)
			return base;

		Path gameFolder = Paths.get(rpgProject.getPath()).getFileName();
		return base.resolve(gameFolder == null ? "Juego RPG Maker" : gameFolder.toString());
	}

	void validateProjectOutput(Path destination) throws IOException {
		if (Files.exists(destination, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
			Path realDestination = destination.toRealPath();
			Path expected = destination.getParent().toRealPath().resolve(destination.getFileName());
			if (Files.isSymbolicLink(destination) || !realDestination.equals(expected))
				throw new IOException("La subcarpeta del juego redirige a otra ubicación.");
			if (realDestination.equals(Paths.get(rpgProject.getPath()).toRealPath()))
				throw new IOException("Elige una carpeta base distinta para evitar escribir sobre el juego.");
		}
	}

	private void openOutputFolder() {
		Path folder = projectOutputDirectory();
		try {
			Desktop.getDesktop().open(folder.toFile());
		} catch (IOException | UnsupportedOperationException | IllegalArgumentException error) {
			JOptionPane.showMessageDialog(mainWindow, "No se pudo abrir la carpeta:\n" + folder,
					"Abrir carpeta", JOptionPane.ERROR_MESSAGE);
		}
	}

	private JPanel createWorkflow() {
		JPanel panel = new JPanel(new GridLayout(0, 1, 0, 9));
		JLabel title = new JLabel("Desencriptar recursos de RPG Maker MV/MZ");
		title.setFont(title.getFont().deriveFont(Font.BOLD, 22.0f));
		panel.add(title);
		panel.add(pathRow("Juego", sourceField, chooseProject));
		panel.add(pathRow("Destino", outputField, chooseOutput, showOutput));

		JPanel actions = new JPanel(new BorderLayout(14, 0));
		decryptAll.setFont(decryptAll.getFont().deriveFont(Font.BOLD));
		actions.add(decryptAll, BorderLayout.WEST);
		actions.add(status, BorderLayout.CENTER);
		panel.add(actions);
		panel.setBorder(BorderFactory.createEmptyBorder(4, 4, 13, 4));
		chooseProject.addActionListener(ActionListener.selectRPGMDir(this, false));
		chooseOutput.addActionListener(ActionListener.changeOutputDirectory(this));
		showOutput.addActionListener(e -> openOutputFolder());
		decryptAll.addActionListener(e -> startDecryption());
		return panel;
	}

	private JPanel pathRow(String label, JTextField field, JButton... buttons) {
		JPanel row = new JPanel(new BorderLayout(10, 0));
		JLabel caption = new JLabel(label);
		caption.setPreferredSize(new Dimension(58, caption.getPreferredSize().height));
		caption.setLabelFor(field);
		field.setEditable(false);
		JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 5, 0));
		for (JButton button : buttons)
			actions.add(button);
		row.add(caption, BorderLayout.WEST);
		row.add(field, BorderLayout.CENTER);
		row.add(actions, BorderLayout.EAST);
		return row;
	}

	/**
	 * GUI Constructor
	 */
	public GUI() {
		// Create and Setup components
		this.createMainWindow();
		this.createMainMenu();
		this.guiAbout = new About("About " + Config.PROGRAM_NAME, this.mainWindow);
		this.createWindowGUI();

		this.mainMenu.assignActionListeners(this);
		this.mainMenu.openOutputDirExplorer.addActionListener(e -> openOutputFolder());
		this.mainMenu.doClearOutputDir.addActionListener(e -> {
			Path folder = projectOutputDirectory();
			if (rpgProject != null && confirmClearOutput(folder))
				new WorkerDirectoryClearing(this, folder.toString()).actionPerformed(e);
		});
		this.setNewOutputDir(App.outputDir);
		this.mainWindow.pack();
		this.mainWindow.setLocationRelativeTo(null);
		this.mainWindow.setVisible(true);

		// Add Update-Check
		if(Config.UPDATE_CHECK) {
			if(Functions.strToBool(App.preferences.getConfig(Preferences.AUTO_CHECK_FOR_UPDATES, "true")))
				new Update(this, true);
		}
	}

	/**
	 * Returns the Main-Window
	 *
	 * @return - Main-Window
	 */
	JFrame getMainWindow() {
		return mainWindow;
	}

	/**
	 * Returns the Main-Menu
	 *
	 * @return - Main-Menu
	 */
	Menu getMainMenu() {
		return mainMenu;
	}

	/**
	 * Returns the RPG-Project
	 *
	 * @return - RPG-Project
	 */
	RPG_Project getRpgProject() {
		return rpgProject;
	}

	/**
	 * Sets the RPG-Project
	 *
	 * @param rpgProject - RPG-Project
	 */
	void setRpgProject(RPG_Project rpgProject) {
		this.rpgProject = rpgProject;
	}

	/**
	 * Returns the Decrypter Object
	 *
	 * @return - Decrypter-Object
	 */
	Decrypter getDecrypter() {
		return decrypter;
	}

	/**
	 * Sets the Decrypter Object
	 *
	 * @param decrypter - Decrypter Object
	 */
	void setDecrypter(Decrypter decrypter) {
		this.decrypter = decrypter;
	}

	/**
	 * Returns the GUI-About Object
	 *
	 * @return - GUI-About Object
	 */
	About getGuiAbout() {
		return guiAbout;
	}

	/**
	 * Dispose the GUI
	 */
	public void dispose() {
		this.guiAbout.dispose();
		this.mainWindow.dispose();
	}

	/**
	 * Creates and assign the MainFrame
	 */
	private void createMainWindow() {
		this.mainWindow = new JFrame("RPG Maker MV/MZ · Desencriptador de recursos");
		this.mainWindow.setPreferredSize(new Dimension(955, 720));

		// Center the Window
		this.mainWindow.setLocationRelativeTo(null);
		this.mainWindow.pack();

		// Change close Action
		this.mainWindow.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		this.mainWindow.addWindowListener(new java.awt.event.WindowAdapter() {
			@Override
			public void windowClosing(java.awt.event.WindowEvent event) {
				if (!extractionRunning)
					App.closeGUI();
			}
		});
	}

	/**
	 * Creates and assign the Main-Menu
	 */
	private void createMainMenu() {
		this.mainMenu = new Menu();
		this.mainWindow.setJMenuBar(this.mainMenu);

		// Set Menu-Settings
		this.mainMenu.loadSettings();
	}

	/**
	 * Creates all Components for the Window
	 */
	private void createWindowGUI() {
		JPanel middleStuffWrapper = new JPanel(new BorderLayout());
		JPanel middleFileContainer = new JPanel(new BorderLayout());

		// Design stuff
		this.projectFilesPanel.setLayout(new BorderLayout());
		this.projectFilesPanel.setBorder(BorderFactory.createTitledBorder("Archivos del juego"));
		this.windowPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		// Assign to the main comps
		middleFileContainer.add(this.projectFilesPanel, BorderLayout.CENTER);

		this.projectInfo.reset();
		middleStuffWrapper.add(this.projectInfo, BorderLayout.NORTH);
		middleStuffWrapper.add(middleFileContainer, BorderLayout.CENTER);

		this.windowPanel.add(createWorkflow(), BorderLayout.NORTH);
		this.windowPanel.add(middleStuffWrapper, BorderLayout.CENTER);
		this.resetFileList();
		this.mainWindow.add(this.windowPanel, BorderLayout.CENTER);
	}

	/**
	 * Resets the File-List Panel
	 */
	void resetFileList() {
		JLabelWrap filesListText = new JLabelWrap("Aquí se mostrarán los archivos del juego.");
		filesListText.setColumns(20);
		filesListText.setForeground(Color.GRAY);
		filesListText.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));

		this.projectFilesPanel.removeAll();
		this.projectFilesPanel.add(filesListText, BorderLayout.NORTH);
		this.projectFilesPanel.validate();
	}

	/**
	 * Opens the RPG-MV-Project
	 *
	 * @param currentDirectory - Current RPG-Maker Directory
	 * @param showInfoWindow - Show Info-Window if done
	 */
	void openRPGProject(String currentDirectory, boolean showInfoWindow) {
		if(currentDirectory == null) {
			PathException pe = new PathException("currentDirectory can't be null!", (String) null);
			pe.printStackTrace();
			return;
		}

		setExtractionRunning(true);
		setStatus("Buscando archivos del juego…");
		WorkerOpenRPGDir openRPG = new WorkerOpenRPGDir(this, currentDirectory, showInfoWindow);
		openRPG.execute();
	}

	/**
	 * Opens the RPG-MV-Project & Decrypts it
	 *
	 * @param currentDirectory - Current RPG-Maker Directory
	 */
	void openRPGProjectDecrypt(String currentDirectory) {
		WorkerOpenRPGDir openRPG = new WorkerOpenRPGDir(this, currentDirectory, false);
		openRPG.showImportantMessages = true;
		openRPG.decryptWhenDone = true;
		openRPG.closeProjectWhenDone = true;
		openRPG.execute();
	}

	/**
	 * Opens the RPG-MV-Project & Encrypts it
	 *
	 * @param currentDirectory - Current RPG-Maker Directory
	 */
	void openRPGProjectEncrypt(String currentDirectory) {
		WorkerOpenRPGDir openRPG = new WorkerOpenRPGDir(this, currentDirectory, false);
		openRPG.showImportantMessages = true;
		openRPG.encryptWhenDone = true;
		openRPG.closeProjectWhenDone = true;
		openRPG.execute();
	}

	/**
	 * Updates the base directory used to create per-game output folders.
	 *
	 * @param newOutputDir - Base output directory
	 */
	void setNewOutputDir(String newOutputDir) {
		App.outputDir = Paths.get(newOutputDir).toAbsolutePath().normalize().toString();
		refreshProjectPaths();
	}

	/**
	 * Removes everything from the open RPG-Project also removes UI-Changes
	 */
	void closeRPGProject() {
		setRpgProject(null);
		setDecrypter(null);

		mainMenu.enableOnRPGProject(false, this);
		mainMenu.deAssignRPGActionListener();

		resetFileList();
		projectInfo.reset();
		setStatus("Selecciona la carpeta del juego.");
		refreshProjectPaths();
	}

	/**
	 * Assigns the Decryption Code
	 */
	void assignDecryptKey() {
		String defaultValue = getDecrypter().getDecryptCode() == null ? "" : getDecrypter().getDecryptCode();
		String value = JOptionPane.showInputDialog(getMainWindow(), "Enter Decryption-Code:", defaultValue);

		if(value != null) {
			value = value.toLowerCase().trim();

			if(value.matches("[0-9a-f]{32}")) {
				getDecrypter().setDecryptCode(value);
				projectInfo.setEncryptionKey(value);
				projectInfo.refresh();
				mainMenu.disableOnNoKey(true, this);
				refreshProjectPaths();
			} else {
				ErrorWindow ew = new ErrorWindow("La clave debe tener 32 caracteres hexadecimales.", ErrorWindow.ERROR_LEVEL_WARNING, false);
				ew.show();
			}
		}
	}

	/**
	 * Changes the Header-Signature
	 */
	void changeHeaderSignature() {
		JTextField headerLen = new JTextField();
		headerLen.setText(String.valueOf(getDecrypter().getHeaderLen()));
		JTextField signature = new JTextField();
		signature.setText(getDecrypter().getSignature());
		JTextField version = new JTextField();
		version.setText(getDecrypter().getVersion());
		JTextField remain = new JTextField();
		remain.setText(getDecrypter().getRemain());

		Object[] fields = {
				"Header-Length:", headerLen,
				"Header-Signature:", signature,
				"Header-Version:", version,
				"Header-Remain:", remain
		};

		int option = JOptionPane.showConfirmDialog(getMainWindow(), fields, "Change-Header Values", JOptionPane.OK_CANCEL_OPTION);

		if(option == JOptionPane.OK_OPTION) {
			headerLen.setText(headerLen.getText().trim());
			signature.setText(signature.getText().toLowerCase().trim());
			version.setText(version.getText().toLowerCase().trim());
			remain.setText(remain.getText().toLowerCase().trim());
			ArrayList<String> errors = new ArrayList<>();
			boolean changes = false;

			if(headerLen.getText().matches("[0-9]+")) {
				int headerLength = Integer.parseInt(headerLen.getText());
				getDecrypter().setHeaderLen(headerLength);
				projectInfo.setHeaderLen(headerLength);
				changes = true;
			} else
				errors.add("Header Length can be only numbers!");

			if(signature.getText().matches("[0-9a-f]+")) {
				getDecrypter().setSignature(signature.getText());
				projectInfo.setSignature(signature.getText());
				changes = true;
			} else
				errors.add("Only 0-9 and A-F are allowed for the Signature!");

			if(version.getText().matches("[0-9a-f]+")) {
				getDecrypter().setVersion(version.getText());
				projectInfo.setVersion(version.getText());
				changes = true;
			} else
				errors.add("Only 0-9 and A-F are allowed for the Version!");

			if(remain.getText().matches("[0-9a-f]+")) {
				getDecrypter().setRemain(remain.getText());
				projectInfo.setRemain(remain.getText());
				changes = true;
			} else
				errors.add("Only 0-9 and A-F are allowed for the Remain!");

			if(errors.size() > 0) {
				StringBuilder errorText = new StringBuilder();
				for(String e : errors)
					errorText.append(e).append(Const.NEW_LINE);

				ErrorWindow ew = new ErrorWindow(
						"There were some Errors in your inputs, these were are ignored:" + Const.NEW_LINE + Const.NEW_LINE + errorText,
						ErrorWindow.ERROR_LEVEL_WARNING,
						false
				);
				ew.show(getMainWindow());
			}

			if(changes) {
				projectInfo.refresh();

				mainMenu.resetHeaderToDefault.setEnabled(true);
				mainMenu.resetHeaderToDefaultE.setEnabled(true);
			}
		}
	}

	/**
	 * Resets header values to the default
	 */
	void resetHeaderValues() {
		getDecrypter().setHeaderLen(Decrypter.DEFAULT_HEADER_LEN);
		getDecrypter().setSignature(Decrypter.DEFAULT_SIGNATURE);
		getDecrypter().setVersion(Decrypter.DEFAULT_VERSION);
		getDecrypter().setRemain(Decrypter.DEFAULT_REMAIN);

		projectInfo.setValuesFromDecrypter(getDecrypter());
		projectInfo.refresh();

		mainMenu.resetHeaderToDefault.setEnabled(false);
		mainMenu.resetHeaderToDefaultE.setEnabled(false);
	}

	/**
	 * Sets the Extracted key, refreshes the displayed value and enables certain features
	 */
	void setExtractedKey() {
		if(this.getDecrypter().getDecryptCode() == null) {
			ErrorWindow errorWindow = new ErrorWindow(
					"No Key found!...",
					ErrorWindow.ERROR_LEVEL_ERROR,
					false
			);
			errorWindow.show(this.getMainWindow());

			return;
		}

		this.projectInfo.setEncryptionKey(this.getDecrypter().getDecryptCode());
		this.projectInfo.refresh();
		this.getMainMenu().disableOnNoKey(true, this);
		this.refreshActions();

		InfoWindow infoWindow = new InfoWindow(
			"Key extracted! It may results in wrong en/decryption..."
		);

		infoWindow.show(this.getMainWindow());
	}
}
