//
//  GamesViewController.swift
//  Rush or Risk
//
//  Created by Otis Young on 3/30/25.
//

import UIKit
import SpriteKit

class GameViewController: UIViewController {

    private let skView = SKView(frame: .zero)
    private let gameCenterButtons = UIStackView()
    private var gameScene: GameScene
    private var campaign: CampaignScore?
    private var campaignPlayer: String?
    var onExit: (() -> Void)?
    private var previousPopGestureState: Bool?

    init(mode: GameMode = .level(1)) {
        self.gameScene = GameScene(size: CGSize(width: 844, height: 390), mode: mode)
        super.init(nibName: nil, bundle: nil)
        if mode == .level(1) {
            campaign = CampaignScore()
            campaignPlayer = ArcadeGameCenter.shared.playerID
        }
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func viewDidLoad() {
        super.viewDidLoad()

        view.backgroundColor = .black
        skView.translatesAutoresizingMaskIntoConstraints = false
        skView.ignoresSiblingOrder = true
        skView.isMultipleTouchEnabled = false
        self.view.addSubview(skView)
        NSLayoutConstraint.activate([
            skView.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            skView.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            skView.topAnchor.constraint(equalTo: view.topAnchor),
            skView.bottomAnchor.constraint(equalTo: view.bottomAnchor)
        ])

        configureGameCenterButtons()
        present(gameScene)

        NotificationCenter.default.addObserver(
            self,
            selector: #selector(appDidEnterBackground),
            name: UIApplication.didEnterBackgroundNotification,
            object: nil
        )
        NotificationCenter.default.addObserver(
            self,
            selector: #selector(appWillResignActive),
            name: UIApplication.willResignActiveNotification,
            object: nil
        )
    }

    private func present(_ scene: GameScene) {
        gameScene = scene
        gameCenterButtons.isHidden = true
        scene.onGameOverChanged = { [weak self] visible in self?.gameCenterButtons.isHidden = !visible }
        scene.onStageRestart = { [weak self] in self?.campaign = nil }
        scene.onStageResult = { [weak self] score, phase in
            guard let self, var campaign = self.campaign, campaign.record(score, phase: phase) else { return nil }
            self.campaign = campaign
            if campaign.finished {
                ArcadeGameCenter.shared.recordCampaign(campaign, player: self.campaignPlayer)
            }
            return campaign.total
        }
        scene.scaleMode = .resizeFill
        scene.onExit = { [weak self] in self?.onExit?() }
        scene.onNextLevel = { [weak self] level in
            guard let self else { return }
            let next = GameScene(size: self.skView.bounds.size, mode: .level(level))
            self.present(next)
        }
        skView.presentScene(scene, transition: .crossFade(withDuration: 0.35))
    }

    private func configureGameCenterButtons() {
        let leaderboards = UIButton(configuration: .filled(), primaryAction: UIAction(title: "Leaderboards") { _ in
            ArcadeGameCenter.shared.open(.leaderboards)
        })
        let achievements = UIButton(configuration: .filled(), primaryAction: UIAction(title: "Achievements") { _ in
            ArcadeGameCenter.shared.open(.achievements)
        })
        gameCenterButtons.spacing = 8
        gameCenterButtons.translatesAutoresizingMaskIntoConstraints = false
        for button in [leaderboards, achievements] {
            gameCenterButtons.addArrangedSubview(button)
            button.heightAnchor.constraint(greaterThanOrEqualToConstant: 44).isActive = true
        }
        view.addSubview(gameCenterButtons)
        NSLayoutConstraint.activate([
            gameCenterButtons.centerXAnchor.constraint(equalTo: view.safeAreaLayoutGuide.centerXAnchor),
            gameCenterButtons.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -4)
        ])
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        if skView.bounds.size.width > 0, skView.bounds.size.height > 0 {
            gameScene.size = skView.bounds.size
        }
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        setNeedsUpdateOfScreenEdgesDeferringSystemGestures()
        if let gesture = navigationController?.interactivePopGestureRecognizer {
            previousPopGestureState = gesture.isEnabled
            gesture.isEnabled = false
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if let previousPopGestureState {
            navigationController?.interactivePopGestureRecognizer?.isEnabled = previousPopGestureState
        }
    }

    @objc private func appDidEnterBackground() {
        gameScene.pauseGame()
        AudioManager.shared.suspendAll()
    }

    @objc private func appWillResignActive() {
        gameScene.pauseGame()
        AudioManager.shared.suspendAll()
    }

    deinit {
        NotificationCenter.default.removeObserver(self)
    }

    override var prefersStatusBarHidden: Bool {
        return true
    }

    override var supportedInterfaceOrientations: UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .phone ? .landscape : .all
    }

    override var preferredInterfaceOrientationForPresentation: UIInterfaceOrientation {
        .landscapeRight
    }

    override var shouldAutorotate: Bool { true }

    override var preferredScreenEdgesDeferringSystemGestures: UIRectEdge {
        [.left, .right, .bottom]
    }

    override var prefersHomeIndicatorAutoHidden: Bool { true }
}
