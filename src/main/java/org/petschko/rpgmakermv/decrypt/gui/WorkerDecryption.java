package org.petschko.rpgmakermv.decrypt.gui;

import org.petschko.lib.File;
import org.petschko.rpgmakermv.decrypt.App;
import org.petschko.rpgmakermv.decrypt.Preferences;

import javax.swing.JOptionPane;
import javax.swing.ProgressMonitor;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.concurrent.ExecutionException;

class WorkerDecryption extends WorkerEncryption {
	private final boolean restoreImages;
	private Path projectRoot;
	private Path destination;
	private boolean overwrite;
	private int saved;
	private int skipped;
	private int failed;
	private String firstFailure;
	private boolean stopped;

	WorkerDecryption(GUI gui, ArrayList<File> files) {
		this(gui, files, false);
	}

	WorkerDecryption(GUI gui, ArrayList<File> files, boolean restoreImages) {
		super(gui, files, false);
		this.restoreImages = restoreImages;
	}

	@Override
	public void actionPerformed(ActionEvent event) {
		if (gui.isExtractionRunning() || gui.getRpgProject() == null || gui.getDecrypter() == null)
			return;

		projectRoot = Paths.get(gui.getRpgProject().getPath()).toAbsolutePath().normalize();
		destination = Paths.get(alternateOutPutDir == null ? App.outputDir : alternateOutPutDir)
				.toAbsolutePath().normalize();
		overwrite = Boolean.parseBoolean(App.preferences.getConfig(Preferences.OVERWRITE_FILES, "false"));

		if (!restoreImages && gui.getDecrypter().getDecryptCode() == null) {
			JOptionPane.showMessageDialog(gui.getMainWindow(), "Introduce la clave desde el menú Desencriptar.",
					"Falta la clave", JOptionPane.WARNING_MESSAGE);
			return;
		}

		if (!ignoreClearing && Boolean.parseBoolean(
				App.preferences.getConfig(Preferences.CLEAR_OUTPUT_DIR_BEFORE_DECRYPT, "false"))) {
			if (Files.exists(destination) && !gui.confirmClearOutput(destination))
				return;
			try {
				if (Files.exists(destination) && !File.clearDirectory(destination.toString()))
					throw new IOException("No se pudo vaciar la carpeta");
			} catch (IOException error) {
				JOptionPane.showMessageDialog(gui.getMainWindow(), error.getMessage() + "\n" + destination,
						"Carpeta de destino", JOptionPane.ERROR_MESSAGE);
				return;
			}
		}

		progressMonitor = new ProgressMonitor(gui.getMainWindow(),
				restoreImages ? "Recuperando imágenes…" : "Desencriptando archivos…",
				destination.toString(), 0, files.size());
		addPropertyChangeListener(eventChange -> {
			if ("progress".equals(eventChange.getPropertyName()))
				progressMonitor.setProgress((int) eventChange.getNewValue() * files.size() / 100);
		});
		gui.setStatus(restoreImages ? "Recuperando imágenes…" : "Desencriptando…");
		gui.setExtractionRunning(true);
		execute();
	}

	@Override
	protected Void doInBackground() throws IOException {
		Files.createDirectories(destination);
		Path realDestination = destination.toRealPath();
		gui.getDecrypter().setIgnoreFakeHeader(Boolean.parseBoolean(
				App.preferences.getConfig(Preferences.IGNORE_FAKE_HEADER, "true")));

		int processed = 0;
		for (File original : files) {
			if (progressMonitor.isCanceled()) {
				stopped = true;
				break;
			}

			try {
				saveDecryptedFile(original, realDestination);
			} catch (FileAlreadyExistsException existing) {
				skipped++;
			} catch (Exception error) {
				failed++;
				if (firstFailure == null)
					firstFailure = original.getFullFileName() + " · " + error.getMessage();
			}
			setProgress(++processed * 100 / files.size());
		}
		return null;
	}

	private void saveDecryptedFile(File original, Path realDestination) throws Exception {
		Path source = Paths.get(original.getFilePath()).toAbsolutePath().normalize();
		if (!source.startsWith(projectRoot))
			throw new IOException("El archivo está fuera de la carpeta del juego.");

		// Decryption changes the File object's extension. Keep the project's list reusable.
		File resource = new File(original.getFilePath());
		gui.getDecrypter().decryptFile(resource, restoreImages);
		if (resource.getContent() == null || resource.isFileEncryptedExt())
			throw new IOException("No se pudo desencriptar el contenido.");

		Path relative = projectRoot.relativize(source);
		Path target = destination.resolve(relative).resolveSibling(resource.getFullFileName());
		Path parent = realDestination;
		for (Path component : destination.relativize(target.getParent())) {
			if (component.toString().isEmpty())
				continue;
			parent = parent.resolve(component);
			try {
				Files.createDirectory(parent);
			} catch (FileAlreadyExistsException existing) {
				if (!Files.isDirectory(parent, java.nio.file.LinkOption.NOFOLLOW_LINKS)
						|| !parent.toRealPath().startsWith(realDestination))
					throw new IOException("La ruta de salida redirige a otra carpeta.", existing);
			}
		}
		target = parent.resolve(target.getFileName());
		if (Files.isSymbolicLink(target))
			throw new IOException("El archivo de destino es un enlace.");
		if (!overwrite && Files.exists(target))
			throw new FileAlreadyExistsException(target.toString());

		Path temp = Files.createTempFile(parent, ".rpg-", ".tmp");
		try {
			Files.write(temp, resource.getContent());
			if (overwrite) {
				try {
					Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
				} catch (AtomicMoveNotSupportedException unsupported) {
					Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
				}
			} else {
				Files.move(temp, target);
			}
			saved++;
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	@Override
	protected void done() {
		progressMonitor.close();
		gui.setExtractionRunning(false);
		String totals = saved + " guardados · " + skipped + " ya existían · " + failed + " con errores";
		String heading = stopped ? "Proceso cancelado" : "Resultado";
		int messageType = failed == 0 ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE;
		try {
			get();
		} catch (InterruptedException error) {
			Thread.currentThread().interrupt();
			heading = "Proceso interrumpido";
			messageType = JOptionPane.ERROR_MESSAGE;
		} catch (ExecutionException error) {
			heading = "Error al procesar la extracción";
			firstFailure = error.getCause().getMessage();
			messageType = JOptionPane.ERROR_MESSAGE;
		}
		if (closeProjectWhenDone)
			gui.closeRPGProject();
		gui.setStatus(heading + " · " + totals);
		JOptionPane.showMessageDialog(gui.getMainWindow(),
				totals + "\n\nDestino\n" + destination
						+ (firstFailure == null ? "" : "\n\nPrimer error\n" + firstFailure),
				heading, messageType);
	}
}
