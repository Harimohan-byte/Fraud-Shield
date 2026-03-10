#!/usr/bin/env python3
"""
FraudShield — Multinomial Naive Bayes Training Script
======================================================
Trains a Naive Bayes spam classifier on the SMS Spam Collection dataset and
exports model parameters to model.json for use by SpamClassifier.kt.

Dataset: https://archive.ics.uci.edu/ml/datasets/SMS+Spam+Collection
File: SMSSpamCollection (tab-separated: label \t message)

Usage:
    pip install scikit-learn pandas numpy
    python train_model.py --input SMSSpamCollection --output model.json

The generated model.json is placed in:
    app/src/main/assets/model.json
"""

import argparse
import json
import re
import math
from collections import defaultdict
from pathlib import Path


def preprocess(text: str) -> list[str]:
    """
    Mirrors the preprocessing in SpamClassifier.kt:
      1. Lowercase
      2. Remove non-alphanumeric characters
      3. Tokenize by whitespace
      4. Filter tokens with length < 2
    """
    text = text.lower()
    text = re.sub(r'[^a-z0-9\s]', ' ', text)
    tokens = text.split()
    return [t for t in tokens if len(t) >= 2]


def train(dataset_path: str) -> dict:
    """
    Trains a Multinomial Naive Bayes model with Laplace (add-1) smoothing.

    Returns a dict matching the NaiveBayesModel schema expected by the Android app:
      {
        "class_priors": {"ham": logP(ham), "spam": logP(spam)},
        "word_log_probabilities": {
          "ham":  {"word": logP(word|ham), ...},
          "spam": {"word": logP(word|spam), ...}
        },
        "vocabulary_size": int,
        "version": str,
        "trained_on": str,
        "accuracy": float
      }
    """
    # --- Load dataset ---
    messages = []
    labels = []
    with open(dataset_path, 'r', encoding='utf-8') as f:
        for line in f:
            parts = line.strip().split('\t', 1)
            if len(parts) == 2:
                label, message = parts
                labels.append(label.strip().lower())   # 'ham' or 'spam'
                messages.append(message.strip())

    print(f"Loaded {len(messages)} messages ({labels.count('ham')} ham, {labels.count('spam')} spam)")

    # --- Count class occurrences ---
    class_counts = defaultdict(int)
    for label in labels:
        class_counts[label] += 1

    total_docs = len(labels)

    # --- Build vocabulary and word counts per class ---
    word_counts = {c: defaultdict(int) for c in class_counts}
    class_total_words = defaultdict(int)

    for message, label in zip(messages, labels):
        tokens = preprocess(message)
        for token in tokens:
            word_counts[label][token] += 1
            class_total_words[label] += 1

    # --- Build vocabulary (union of all words) ---
    vocab = set()
    for c in class_counts:
        vocab.update(word_counts[c].keys())
    vocab_size = len(vocab)
    print(f"Vocabulary size: {vocab_size} unique tokens")

    # --- Compute log priors ---
    class_priors = {
        c: math.log(count / total_docs)
        for c, count in class_counts.items()
    }

    # --- Compute log likelihoods with Laplace smoothing ---
    # log P(word | class) = log((count(word, class) + 1) / (total_words_in_class + vocab_size))
    word_log_probs = {}
    for class_name in class_counts:
        word_log_probs[class_name] = {}
        denom = class_total_words[class_name] + vocab_size
        for word in vocab:
            numerator = word_counts[class_name].get(word, 0) + 1
            word_log_probs[class_name][word] = math.log(numerator / denom)

    # --- Evaluate on training set (approximate accuracy) ---
    correct = 0
    for message, true_label in zip(messages, labels):
        tokens = preprocess(message)
        scores = {}
        for class_name in class_counts:
            score = class_priors[class_name]
            for token in tokens:
                score += word_log_probs[class_name].get(token, math.log(1 / (class_total_words[class_name] + vocab_size)))
            scores[class_name] = score
        predicted = max(scores, key=scores.get)
        if predicted == true_label:
            correct += 1

    accuracy = correct / total_docs
    print(f"Training accuracy: {accuracy:.4f} ({correct}/{total_docs})")

    # --- Build output JSON ---
    model = {
        "class_priors": class_priors,
        "word_log_probabilities": word_log_probs,
        "vocabulary_size": vocab_size,
        "version": "1.0.0",
        "trained_on": "SMS Spam Collection Dataset",
        "accuracy": round(accuracy, 4)
    }

    return model


def main():
    parser = argparse.ArgumentParser(description="Train FraudShield Naive Bayes model")
    parser.add_argument('--input', required=True, help='Path to SMSSpamCollection dataset file')
    parser.add_argument('--output', default='model.json', help='Output path for model.json')
    parser.add_argument('--top-words', type=int, default=5000,
                        help='Limit vocabulary to N most informative words (reduces file size)')
    args = parser.parse_args()

    if not Path(args.input).exists():
        print(f"ERROR: Dataset file not found: {args.input}")
        print("Download from: https://archive.ics.uci.edu/ml/datasets/SMS+Spam+Collection")
        return

    model = train(args.input)

    # Optionally prune vocabulary to top N words by spam log-likelihood ratio
    if args.top_words:
        vocab = set(model['word_log_probabilities']['ham'].keys())
        print(f"Pruning vocabulary from {len(vocab)} to top {args.top_words} words...")

        # Score words by |log P(w|spam) - log P(w|ham)| (information gain proxy)
        scores = {}
        for word in vocab:
            spam_score = model['word_log_probabilities']['spam'].get(word, -20)
            ham_score = model['word_log_probabilities']['ham'].get(word, -20)
            scores[word] = abs(spam_score - ham_score)

        top_words = sorted(scores, key=scores.get, reverse=True)[:args.top_words]
        top_words_set = set(top_words)

        # Filter word log probabilities to only top words
        for class_name in model['word_log_probabilities']:
            model['word_log_probabilities'][class_name] = {
                w: p for w, p in model['word_log_probabilities'][class_name].items()
                if w in top_words_set
            }

        model['vocabulary_size'] = len(top_words_set)
        print(f"Vocabulary pruned to {model['vocabulary_size']} words")

    with open(args.output, 'w', encoding='utf-8') as f:
        json.dump(model, f, indent=2, ensure_ascii=False)

    output_size_kb = Path(args.output).stat().st_size / 1024
    print(f"\n✓ Model saved to: {args.output} ({output_size_kb:.1f} KB)")
    print(f"  Copy to: app/src/main/assets/model.json")


if __name__ == '__main__':
    main()
